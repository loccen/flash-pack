# ============================================
# FlashPack Backend - Spring Boot 3.2
# 优化版：使用 jlink 定制极简 JRE 瘦身
# ============================================

# 构建阶段
FROM maven:3.9-eclipse-temurin-17-alpine AS builder

WORKDIR /app

# 配置 Maven 镜像加速 (国内构建加速)
RUN mkdir -p /root/.m2 && \
    echo '<?xml version="1.0" encoding="UTF-8"?><settings xmlns="http://maven.apache.org/SETTINGS/1.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.0.0 http://maven.apache.org/xsd/settings-1.0.0.xsd"><mirrors><mirror><id>aliyun</id><mirrorOf>central</mirrorOf><name>Aliyun</name><url>https://maven.aliyun.com/repository/central</url></mirror></mirrors></settings>' > /root/.m2/settings.xml

# 1. 复制依赖定义并下载 (利用构建缓存)
COPY pom.xml .
RUN mvn dependency:go-offline -B

# 2. 编译打包
COPY src ./src
RUN mvn package -DskipTests -B

# 3. 定制极简 JRE
# 根据 Spring Boot 3.2 运行需求，仅包含必要的 Java 模块
RUN $JAVA_HOME/bin/jlink \
    --add-modules java.base,java.sql,java.naming,java.desktop,java.management,java.instrument,java.security.jgss,java.xml,jdk.unsupported,jdk.crypto.cryptoki,java.net.http \
    --verbose \
    --strip-debug \
    --compress 2 \
    --no-header-files \
    --no-man-pages \
    --output /jre-minimal

# ============================================
# 运行阶段
# ============================================
FROM alpine:3.19

LABEL maintainer="FlashPack Team"
LABEL description="FlashPack Backend Service (Minimized)"

# 安装最小运行时依赖：时区、CA 证书和运行后端所需的 Docker CLI
RUN apk add --no-cache tzdata ca-certificates docker-cli && \
    cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime && \
    echo "Asia/Shanghai" > /etc/timezone

WORKDIR /app

# 从构建阶段复制定制 JRE 和应用 JAR
COPY --from=builder /jre-minimal /jre
COPY --from=builder /app/target/*.jar app.jar

# 设置环境变量，使用定制 JRE
ENV JAVA_HOME=/jre
ENV PATH="$JAVA_HOME/bin:$PATH"

# 暴露端口
EXPOSE 8080

# 启动命令
ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
