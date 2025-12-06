#!/bin/bash
# FlashPack Android APK 构建脚本
# 在 Docker 容器内执行

set -e

echo "=========================================="
echo "FlashPack Android Builder"
echo "=========================================="

# 检查必要的环境变量
if [ -z "$APP_UUID" ]; then
    echo "错误: APP_UUID 未设置"
    exit 1
fi

if [ -z "$SHARD_PACKAGE_NAME" ]; then
    echo "错误: SHARD_PACKAGE_NAME 未设置"
    exit 1
fi

if [ -z "$STORE_PASS" ]; then
    echo "错误: STORE_PASS 未设置"
    exit 1
fi

if [ -z "$KEY_ALIAS" ]; then
    echo "错误: KEY_ALIAS 未设置"
    exit 1
fi

# 工作目录
WORK_DIR="/workspace"
TEMPLATE_APK="${WORK_DIR}/template.apk"
OUTPUT_APK="${WORK_DIR}/output/${APP_UUID}.apk"
KEYSTORE="${WORK_DIR}/keystore.jks"

echo "[1/7] 检查输入文件..."
ls -la ${WORK_DIR}/

echo "[2/7] 解包模板 APK..."
apktool d -f -o ${WORK_DIR}/unpacked ${TEMPLATE_APK}

echo "[3/7] 替换应用图标..."
if [ -f "${WORK_DIR}/icon.png" ]; then
    # 替换不同分辨率的图标
    for dir in ${WORK_DIR}/unpacked/res/mipmap-*; do
        if [ -d "$dir" ]; then
            cp ${WORK_DIR}/icon.png "$dir/ic_launcher.png" 2>/dev/null || true
            cp ${WORK_DIR}/icon.png "$dir/ic_launcher_round.png" 2>/dev/null || true
        fi
    done
    for dir in ${WORK_DIR}/unpacked/res/drawable-*; do
        if [ -d "$dir" ]; then
            cp ${WORK_DIR}/icon.png "$dir/ic_launcher.png" 2>/dev/null || true
        fi
    done
    echo "图标替换完成"
fi

echo "[4/7] 替换启动图..."
if [ -f "${WORK_DIR}/splash.png" ]; then
    for dir in ${WORK_DIR}/unpacked/res/drawable-*; do
        if [ -d "$dir" ]; then
            cp ${WORK_DIR}/splash.png "$dir/splash.png" 2>/dev/null || true
        fi
    done
    echo "启动图替换完成"
fi

echo "[5/7] 注入配置文件..."
mkdir -p ${WORK_DIR}/unpacked/assets
cat > ${WORK_DIR}/unpacked/assets/config.json << EOF
{
    "app_uuid": "${APP_UUID}",
    "shard_package_name": "${SHARD_PACKAGE_NAME}",
    "version": "1.0.0",
    "build_time": "$(date -u +%Y-%m-%dT%H:%M:%SZ)"
}
EOF
echo "配置注入完成:"
cat ${WORK_DIR}/unpacked/assets/config.json

echo "[6/7] 回编译 APK..."
apktool b -o ${WORK_DIR}/unsigned.apk ${WORK_DIR}/unpacked

echo "[7/8] 字节对齐..."
mkdir -p ${WORK_DIR}/output
zipalign -f -v 4 ${WORK_DIR}/unsigned.apk ${WORK_DIR}/aligned.apk

echo "[8/8] 签名 APK..."
apksigner sign \
    --ks ${KEYSTORE} \
    --ks-pass pass:${STORE_PASS} \
    --ks-key-alias ${KEY_ALIAS} \
    --key-pass pass:${KEY_PASS:-${STORE_PASS}} \
    --out ${OUTPUT_APK} \
    ${WORK_DIR}/aligned.apk

echo "=========================================="
echo "构建完成!"
echo "输出文件: ${OUTPUT_APK}"
echo "=========================================="

# 验证签名
apksigner verify --print-certs ${OUTPUT_APK}

# 清理临时文件
rm -rf ${WORK_DIR}/unpacked ${WORK_DIR}/unsigned.apk ${WORK_DIR}/aligned.apk

echo "构建成功!"
