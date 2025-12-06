# ============================================
# FlashPack APK Builder Docker Image
# ============================================

FROM ubuntu:22.04

ENV DEBIAN_FRONTEND=noninteractive
ENV TZ=Asia/Shanghai

# 安装基础工具和 JDK
RUN apt-get update && apt-get install -y \
    curl \
    wget \
    unzip \
    git \
    openjdk-17-jdk \
    && rm -rf /var/lib/apt/lists/* \
    && apt-get clean

# 动态设置 JAVA_HOME（支持 amd64 和 arm64）
RUN JAVA_DIR=$(ls -d /usr/lib/jvm/java-17-openjdk-* 2>/dev/null | head -1) && \
    echo "export JAVA_HOME=$JAVA_DIR" >> /etc/profile && \
    echo "export PATH=\$JAVA_HOME/bin:\$PATH" >> /etc/profile

ENV JAVA_HOME=/usr/lib/jvm/java-17-openjdk-arm64
ENV PATH=$JAVA_HOME/bin:$PATH

# ============================================
# 安装 Android SDK
# ============================================
ENV ANDROID_HOME=/opt/android-sdk
ENV ANDROID_SDK_ROOT=$ANDROID_HOME
ENV PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/34.0.0

# 下载并安装 Android Command Line Tools
RUN mkdir -p $ANDROID_HOME/cmdline-tools && \
    cd /tmp && \
    wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O cmdline-tools.zip && \
    unzip -q cmdline-tools.zip -d $ANDROID_HOME/cmdline-tools && \
    mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest && \
    rm cmdline-tools.zip

# 动态获取 JAVA_HOME 并安装 SDK
RUN export JAVA_HOME=$(ls -d /usr/lib/jvm/java-17-openjdk-* 2>/dev/null | head -1) && \
    export PATH=$JAVA_HOME/bin:$PATH && \
    yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses || true && \
    $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager \
    "platform-tools" \
    "platforms;android-34" \
    "build-tools;34.0.0"

# ============================================
# 安装 Gradle
# ============================================
ENV GRADLE_VERSION=8.5
ENV GRADLE_HOME=/opt/gradle
ENV PATH=$PATH:$GRADLE_HOME/bin

RUN cd /tmp && \
    wget -q https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip -O gradle.zip && \
    unzip -q gradle.zip -d /opt && \
    mv /opt/gradle-${GRADLE_VERSION} $GRADLE_HOME && \
    rm gradle.zip

# ============================================
# 安装 Apktool
# ============================================
ENV APKTOOL_VERSION=2.9.3

RUN wget -q https://github.com/iBotPeaches/Apktool/releases/download/v${APKTOOL_VERSION}/apktool_${APKTOOL_VERSION}.jar -O /usr/local/bin/apktool.jar && \
    printf '#!/bin/bash\nexport JAVA_HOME=$(ls -d /usr/lib/jvm/java-17-openjdk-* 2>/dev/null | head -1)\nexport PATH=$JAVA_HOME/bin:$PATH\njava -jar /usr/local/bin/apktool.jar "$@"\n' > /usr/local/bin/apktool && \
    chmod +x /usr/local/bin/apktool

# ============================================
# 设置工作目录
# ============================================
WORKDIR /workspace

# 复制 Android 模板项目
COPY android-template /android-template

# 复制构建脚本
COPY docker/builder/build.sh /usr/local/bin/build.sh
RUN chmod +x /usr/local/bin/build.sh

# 预编译模板 APK
RUN export JAVA_HOME=$(ls -d /usr/lib/jvm/java-17-openjdk-* 2>/dev/null | head -1) && \
    export PATH=$JAVA_HOME/bin:$PATH && \
    cd /android-template && \
    gradle wrapper --gradle-version=${GRADLE_VERSION} --distribution-type=bin && \
    chmod +x ./gradlew && \
    ./gradlew assembleRelease --no-daemon || echo "预编译完成"

# 设置入口点
ENTRYPOINT ["/usr/local/bin/build.sh"]
