#!/bin/bash
# ============================================
# FlashPack APK 构建脚本
# 在 Docker 容器中执行
# ============================================

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# ============================================
# 环境变量检查
# ============================================
log_info "检查环境变量..."

: "${APP_UUID:?APP_UUID 环境变量未设置}"
: "${APP_NAME:=FlashPack}"
: "${SHARD_PACKAGE_NAME:=@flashpack/shard-001}"

# 证书相关（可选，如果没有则自动生成）
STORE_PASS="${STORE_PASS:-flashpack123}"
KEY_PASS="${KEY_PASS:-flashpack123}"
KEY_ALIAS="${KEY_ALIAS:-flashpack}"

log_info "APP_UUID: $APP_UUID"
log_info "APP_NAME: $APP_NAME"
log_info "SHARD_PACKAGE_NAME: $SHARD_PACKAGE_NAME"

# ============================================
# 目录设置
# ============================================
WORK_DIR="/workspace"
TEMPLATE_DIR="/android-template"
OUTPUT_DIR="$WORK_DIR/output"
BUILD_DIR="/tmp/build_${APP_UUID}"

mkdir -p "$OUTPUT_DIR"
mkdir -p "$BUILD_DIR"

# ============================================
# 步骤 1: 检查/编译模板 APK
# ============================================
TEMPLATE_APK="$TEMPLATE_DIR/app/build/outputs/apk/release/app-release-unsigned.apk"

if [ ! -f "$TEMPLATE_APK" ]; then
    log_info "模板 APK 不存在，开始编译..."
    
    cd "$TEMPLATE_DIR"
    
    # 使用 Gradle 编译
    if [ -f "./gradlew" ]; then
        chmod +x ./gradlew
        ./gradlew assembleRelease --no-daemon --stacktrace
    else
        gradle assembleRelease --no-daemon --stacktrace
    fi
    
    if [ ! -f "$TEMPLATE_APK" ]; then
        log_error "模板 APK 编译失败"
        exit 1
    fi
    
    log_success "模板 APK 编译完成"
else
    log_info "使用已存在的模板 APK"
fi

# ============================================
# 步骤 2: 反编译 APK
# ============================================
log_info "反编译 APK..."

DECOMPILE_DIR="$BUILD_DIR/decompiled"
apktool d -f -o "$DECOMPILE_DIR" "$TEMPLATE_APK"

log_success "反编译完成"

# ============================================
# 步骤 3: 注入配置
# ============================================
log_info "注入应用配置..."

# 创建 assets 目录
mkdir -p "$DECOMPILE_DIR/assets"

# 生成 config.json
cat > "$DECOMPILE_DIR/assets/config.json" << EOF
{
    "app_uuid": "$APP_UUID",
    "shard_package_name": "$SHARD_PACKAGE_NAME",
    "version": "1.0.0",
    "build_time": "$(date -u +"%Y-%m-%dT%H:%M:%SZ")"
}
EOF

log_success "配置注入完成"

# ============================================
# 步骤 4: 替换应用名称
# ============================================
log_info "更新应用名称: $APP_NAME"

STRINGS_FILE="$DECOMPILE_DIR/res/values/strings.xml"
if [ -f "$STRINGS_FILE" ]; then
    sed -i "s/<string name=\"app_name\">[^<]*<\/string>/<string name=\"app_name\">$APP_NAME<\/string>/g" "$STRINGS_FILE"
    log_success "应用名称已更新"
fi

# ============================================
# 步骤 5: 替换图标（如果提供）
# ============================================
if [ -f "$WORK_DIR/icon.png" ]; then
    log_info "替换应用图标..."
    
    # 复制到各个 mipmap 目录
    for dir in "$DECOMPILE_DIR"/res/mipmap-*; do
        if [ -d "$dir" ]; then
            cp "$WORK_DIR/icon.png" "$dir/ic_launcher.png" 2>/dev/null || true
            cp "$WORK_DIR/icon.png" "$dir/ic_launcher_round.png" 2>/dev/null || true
        fi
    done
    
    log_success "图标替换完成"
fi

# ============================================
# 步骤 6: 替换启动图（如果提供）
# ============================================
if [ -f "$WORK_DIR/splash.png" ]; then
    log_info "替换启动图..."
    
    mkdir -p "$DECOMPILE_DIR/res/drawable-xxhdpi"
    cp "$WORK_DIR/splash.png" "$DECOMPILE_DIR/res/drawable-xxhdpi/splash.png"
    
    log_success "启动图替换完成"
fi

# ============================================
# 步骤 7: 回编译 APK
# ============================================
log_info "回编译 APK..."

UNSIGNED_APK="$BUILD_DIR/unsigned.apk"
apktool b -o "$UNSIGNED_APK" "$DECOMPILE_DIR"

log_success "回编译完成"

# ============================================
# 步骤 8: 生成或使用证书
# ============================================
KEYSTORE_FILE="$WORK_DIR/keystore.jks"

if [ ! -f "$KEYSTORE_FILE" ]; then
    log_info "生成新的签名证书..."
    
    keytool -genkeypair \
        -v \
        -storetype PKCS12 \
        -keystore "$KEYSTORE_FILE" \
        -alias "$KEY_ALIAS" \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -storepass "$STORE_PASS" \
        -keypass "$KEY_PASS" \
        -dname "CN=FlashPack, OU=FlashPack, O=FlashPack, L=Beijing, ST=Beijing, C=CN"
    
    log_success "证书生成完成"
else
    log_info "使用已提供的证书"
fi

# ============================================
# 步骤 9: 字节对齐
# ============================================
log_info "字节对齐..."

ALIGNED_APK="$BUILD_DIR/aligned.apk"
zipalign -v -p 4 "$UNSIGNED_APK" "$ALIGNED_APK"

log_success "字节对齐完成"

# ============================================
# 步骤 10: 签名 APK
# ============================================
log_info "签名 APK..."

SIGNED_APK="$OUTPUT_DIR/${APP_UUID}.apk"

apksigner sign \
    --ks "$KEYSTORE_FILE" \
    --ks-key-alias "$KEY_ALIAS" \
    --ks-pass "pass:$STORE_PASS" \
    --key-pass "pass:$KEY_PASS" \
    --out "$SIGNED_APK" \
    "$ALIGNED_APK"

log_success "签名完成"

# ============================================
# 验证签名
# ============================================
log_info "验证签名..."
apksigner verify --verbose "$SIGNED_APK"

# ============================================
# 清理临时文件
# ============================================
log_info "清理临时文件..."
rm -rf "$BUILD_DIR"

# ============================================
# 完成
# ============================================
log_success "========================================"
log_success "✅ APK 构建成功!"
log_success "输出文件: $SIGNED_APK"
log_success "文件大小: $(du -h "$SIGNED_APK" | cut -f1)"
log_success "========================================"

exit 0
