# ============================================
# FlashPack Backend - Spring Boot 3.2
# 多阶段构建镜像
# ============================================

# 构建阶段
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /app

# 复制 Maven 配置
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw mvnw

# 配置 Maven 镜像加速
RUN mkdir -p /root/.m2 && \
    echo '<?xml version="1.0" encoding="UTF-8"?>\
    <settings xmlns="http://maven.apache.org/SETTINGS/1.0.0" \
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" \
    xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.0.0 \
    http://maven.apache.org/xsd/settings-1.0.0.xsd">\
    <mirrors>\
    <mirror>\
    <id>aliyun</id>\
    <mirrorOf>central</mirrorOf>\
    <name>Aliyun Maven Mirror</name>\
    <url>https://maven.aliyun.com/repository/central</url>\
    </mirror>\
    </mirrors>\
    </settings>' > /root/.m2/settings.xml

# 下载依赖（利用 Docker 缓存层）
RUN mvn dependency:go-offline -B

# 复制源代码
COPY src ./src

# 构建应用（跳过测试）
RUN mvn package -DskipTests -B

# ============================================
# 运行阶段
# ============================================
FROM eclipse-temurin:17-jre-alpine

LABEL maintainer="FlashPack Team"
LABEL description="FlashPack Backend Service"

# 安装 Docker CLI（用于调用构建容器）
RUN apk add --no-cache docker-cli tzdata && \
    cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime && \
    echo "Asia/Shanghai" > /etc/timezone

WORKDIR /app

# 从构建阶段复制 JAR
COPY --from=builder /app/target/*.jar app.jar

# 暴露端口
EXPOSE 8080

# 健康检查
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

# 启动命令
ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
