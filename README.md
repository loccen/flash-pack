# FlashPack - H5 一键封装平台

FlashPack (闪客) 是一个商业级 SaaS 平台，允许用户将 H5 网址（URL）一键封装为 Android APK 和 iOS WebClip（描述文件）。

## 核心特性

- **极速**：通过 Java 调用 Docker 容器实现秒级自动化构建
- **稳固**：采用"一应用一证书"策略，确保签名持久化，支持覆盖安装
- **防封**：通过 NPM Registry 分发动态配置，实现域名防封与热更新

## 技术栈

### 后端
- Java 17, Spring Boot 3, MyBatis-Plus
- Spring Security (JWT), WebSocket
- MySQL 8.0, Redis, MinIO/OSS

### 前端
- Vue 3 (Composition API), Vite, TypeScript
- Arco Design

### 构建系统
- Docker 容器化构建
- Apktool, apksigner, keytool, Node.js

## 项目结构

```
flash-pack/
├── backend/                    # Spring Boot 后端
├── frontend/                   # Vue 3 前端
├── docker/                     # Docker 相关配置
│   ├── builder/               # Android 构建镜像
│   └── npm-publisher/         # NPM 发布镜像
├── android-template/          # Android 客户端模板
├── sql/                       # 数据库脚本
└── docs/                      # 项目文档
```

## 快速开始

### 环境要求
- JDK 17+
- Node.js 18+
- Docker
- MySQL 8.0
- Redis

### 启动开发环境

```bash
# 后端
cd backend
./mvnw spring-boot:run

# 前端
cd frontend
npm install
npm run dev
```

## 许可证

MIT License
