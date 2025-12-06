<template>
  <div class="home-container">
    <!-- 导航栏 -->
    <nav class="navbar glass-container">
      <div class="logo">
        <span class="logo-icon">⚡</span>
        <span class="logo-text">FlashPack</span>
      </div>
      <div class="nav-actions">
        <a-button type="text" @click="$router.push('/apps')">我的应用</a-button>
        <a-button type="primary" class="gradient-btn" @click="$router.push('/apps/create')">
          <template #icon><icon-plus /></template>
          创建应用
        </a-button>
      </div>
    </nav>

    <!-- Hero 区域 -->
    <section class="hero fade-in">
      <h1 class="hero-title">
        H5 网址<br />
        <span class="gradient-text">一键封装</span>为原生应用
      </h1>
      <p class="hero-subtitle">
        极速构建 Android APK &amp; iOS WebClip<br />
        秒级自动化，一应用一证书，域名热更新
      </p>
      <div class="hero-actions">
        <a-button type="primary" size="large" class="gradient-btn" @click="$router.push('/apps/create')">
          开始使用
          <template #icon><icon-arrow-right /></template>
        </a-button>
        <a-button type="outline" size="large" @click="$router.push('/apps')">
          查看我的应用
        </a-button>
      </div>
    </section>

    <!-- 特性卡片 -->
    <section class="features">
      <div class="feature-card glass-container fade-in" v-for="feature in features" :key="feature.title">
        <div class="feature-icon">{{ feature.icon }}</div>
        <h3 class="feature-title">{{ feature.title }}</h3>
        <p class="feature-desc">{{ feature.description }}</p>
      </div>
    </section>

    <!-- 工作流程 -->
    <section class="workflow fade-in">
      <h2 class="section-title">简单三步，轻松封装</h2>
      <div class="workflow-steps">
        <div class="step" v-for="(step, index) in steps" :key="index">
          <div class="step-number">{{ index + 1 }}</div>
          <div class="step-content">
            <h4>{{ step.title }}</h4>
            <p>{{ step.description }}</p>
          </div>
        </div>
      </div>
    </section>

    <!-- Footer -->
    <footer class="footer">
      <p>© 2024 FlashPack. All rights reserved.</p>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { IconPlus, IconArrowRight } from '@arco-design/web-vue/es/icon'

const features = [
  {
    icon: '⚡',
    title: '极速构建',
    description: 'Docker 容器化构建，秒级生成 APK 和 iOS 配置'
  },
  {
    icon: '🔐',
    title: '稳固签名',
    description: '一应用一证书策略，确保签名持久化，支持覆盖安装'
  },
  {
    icon: '🛡️',
    title: '域名防封',
    description: 'NPM 分发动态配置，域名热更新，主域名解耦'
  },
  {
    icon: '📱',
    title: '双端支持',
    description: '同时生成 Android APK 和 iOS 描述文件'
  }
]

const steps = [
  {
    title: '填写信息',
    description: '输入应用名称、H5 地址，上传图标素材'
  },
  {
    title: '一键构建',
    description: '点击构建，实时查看 Docker 构建日志'
  },
  {
    title: '下载分发',
    description: '获取 APK 和 iOS 配置文件，分发给用户'
  }
]
</script>

<style scoped>
.home-container {
  min-height: 100vh;
  padding: 20px;
}

.navbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 24px;
  margin-bottom: 60px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 12px;
}

.logo-icon {
  font-size: 28px;
}

.logo-text {
  font-size: 24px;
  font-weight: 700;
  color: #fff;
}

.nav-actions {
  display: flex;
  gap: 16px;
}

.hero {
  text-align: center;
  padding: 80px 20px;
  max-width: 800px;
  margin: 0 auto;
}

.hero-title {
  font-size: 56px;
  font-weight: 800;
  color: #fff;
  line-height: 1.2;
  margin-bottom: 24px;
}

.gradient-text {
  background: linear-gradient(135deg, #00d9ff 0%, #00ff88 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}

.hero-subtitle {
  font-size: 18px;
  color: rgba(255, 255, 255, 0.7);
  line-height: 1.8;
  margin-bottom: 40px;
}

.hero-actions {
  display: flex;
  gap: 16px;
  justify-content: center;
}

.features {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(250px, 1fr));
  gap: 24px;
  max-width: 1200px;
  margin: 80px auto;
  padding: 0 20px;
}

.feature-card {
  text-align: center;
  padding: 32px;
  transition: transform 0.3s ease;
}

.feature-card:hover {
  transform: translateY(-8px);
}

.feature-icon {
  font-size: 48px;
  margin-bottom: 16px;
}

.feature-title {
  font-size: 20px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 12px;
}

.feature-desc {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.6);
  line-height: 1.6;
}

.workflow {
  max-width: 800px;
  margin: 80px auto;
  padding: 0 20px;
}

.section-title {
  text-align: center;
  font-size: 32px;
  font-weight: 700;
  color: #fff;
  margin-bottom: 48px;
}

.workflow-steps {
  display: flex;
  flex-direction: column;
  gap: 32px;
}

.step {
  display: flex;
  gap: 24px;
  align-items: flex-start;
}

.step-number {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: linear-gradient(135deg, #00d9ff 0%, #0077ff 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  font-weight: 700;
  color: #fff;
  flex-shrink: 0;
}

.step-content h4 {
  font-size: 18px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 8px;
}

.step-content p {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.6);
}

.footer {
  text-align: center;
  padding: 40px 20px;
  color: rgba(255, 255, 255, 0.4);
  font-size: 14px;
}
</style>
