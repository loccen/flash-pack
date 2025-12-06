# FlashPack Android Builder Image
# 集成 OpenJDK 17, Android SDK Build-Tools, Node.js, Apktool, apksigner

FROM eclipse-temurin:17-jdk-jammy

LABEL maintainer="FlashPack Team"
LABEL description="Android APK Builder with Apktool, Android SDK, and Node.js"

# 设置环境变量
ENV ANDROID_HOME=/opt/android-sdk
ENV PATH="${PATH}:${ANDROID_HOME}/build-tools/34.0.0:${ANDROID_HOME}/platform-tools"
ENV APKTOOL_VERSION=2.9.3
ENV NODE_VERSION=18

# 安装基础工具
RUN apt-get update && apt-get install -y --no-install-recommends \
    wget \
    curl \
    unzip \
    zip \
    git \
    openssl \
    ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# 安装 Node.js
RUN curl -fsSL https://deb.nodesource.com/setup_${NODE_VERSION}.x | bash - \
    && apt-get install -y nodejs \
    && npm install -g npm@latest

# 下载并安装 Android SDK Command-line Tools
RUN mkdir -p ${ANDROID_HOME}/cmdline-tools \
    && cd ${ANDROID_HOME}/cmdline-tools \
    && wget -q https://dl.google.com/android/repository/commandlinetools-linux-10406996_latest.zip -O cmdline-tools.zip \
    && unzip -q cmdline-tools.zip \
    && mv cmdline-tools latest \
    && rm cmdline-tools.zip

# 接受 Android SDK 许可并安装 build-tools
ENV PATH="${PATH}:${ANDROID_HOME}/cmdline-tools/latest/bin"
RUN yes | sdkmanager --licenses \
    && sdkmanager "build-tools;34.0.0" "platform-tools"

# 下载并安装 Apktool
RUN mkdir -p /opt/apktool \
    && cd /opt/apktool \
    && wget -q https://raw.githubusercontent.com/iBotPeaches/Apktool/master/scripts/linux/apktool -O /usr/local/bin/apktool \
    && wget -q https://bitbucket.org/iBotPeaches/apktool/downloads/apktool_${APKTOOL_VERSION}.jar -O /usr/local/bin/apktool.jar \
    && chmod +x /usr/local/bin/apktool

# 创建工作目录
WORKDIR /workspace

# 复制构建脚本
COPY build.sh /opt/scripts/build.sh
RUN chmod +x /opt/scripts/build.sh

# 默认入口
ENTRYPOINT ["/opt/scripts/build.sh"]
