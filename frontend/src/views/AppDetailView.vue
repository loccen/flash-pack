<template>
  <div class="app-detail-container">
    <!-- 返回按钮 -->
    <a-button type="text" class="back-btn" @click="$router.push('/apps')">
      <template #icon><icon-left /></template>
      返回列表
    </a-button>

    <div class="detail-content" v-if="app">
      <!-- 应用信息卡片 -->
      <div class="info-card glass-container fade-in">
        <div class="app-header">
          <div class="app-icon">
            <img v-if="app.iconUrl" :src="app.iconUrl" alt="icon" />
            <span v-else class="default-icon">📱</span>
          </div>
          <div class="app-basic">
            <h1 class="app-name">{{ app.name }}</h1>
            <p class="app-uuid">{{ app.uuid }}</p>
            <a-tag :color="getStatusColor(app.status)" size="large">
              {{ getStatusText(app.status) }}
            </a-tag>
          </div>
          <div class="app-actions">
            <a-button type="primary" class="gradient-btn" @click="$router.push(`/apps/${app.id}/build`)">
              <template #icon><icon-thunderbolt /></template>
              开始构建
            </a-button>
          </div>
        </div>

        <a-divider />

        <div class="info-grid">
          <div class="info-item">
            <span class="label">包名</span>
            <span class="value">{{ app.packageName }}</span>
          </div>
          <div class="info-item">
            <span class="label">创建时间</span>
            <span class="value">{{ formatDate(app.createdAt) }}</span>
          </div>
          <div class="info-item">
            <span class="label">构建次数</span>
            <span class="value">{{ app.buildCount }} 次</span>
          </div>
          <div class="info-item">
            <span class="label">最后构建</span>
            <span class="value">{{ app.lastBuildAt ? formatDate(app.lastBuildAt) : '未构建' }}</span>
          </div>
        </div>
      </div>

      <!-- 域名管理 -->
      <div class="domain-card glass-container fade-in">
        <h3 class="card-title">域名管理</h3>
        <div class="domain-form">
          <a-input 
            v-model="targetUrl" 
            placeholder="H5 目标地址"
            size="large"
          />
          <a-button 
            type="primary" 
            :loading="updating"
            @click="updateUrl"
          >
            更新 URL
          </a-button>
        </div>
        <p class="domain-tip">
          更新 URL 后，已安装的 App 将自动加载新地址（通过 NPM 配置分发）
        </p>
      </div>

      <!-- 下载卡片 -->
      <div class="download-cards">
        <div class="download-card glass-container fade-in">
          <div class="platform-icon">🤖</div>
          <h4>Android APK</h4>
          <a-button 
            v-if="app.apkDownloadUrl"
            type="primary" 
            class="gradient-btn"
            @click="downloadApk"
          >
            <template #icon><icon-download /></template>
            下载 APK
          </a-button>
          <a-button v-else disabled>未构建</a-button>
        </div>
        <div class="download-card glass-container fade-in">
          <div class="platform-icon">🍎</div>
          <h4>iOS WebClip</h4>
          <a-button 
            v-if="app.iosConfigUrl"
            type="primary" 
            @click="downloadIOS"
          >
            <template #icon><icon-download /></template>
            下载配置
          </a-button>
          <a-button v-else @click="generateIOSConfig" :loading="generatingIOS">
            生成配置
          </a-button>
        </div>
      </div>
    </div>

    <!-- 加载状态 -->
    <div class="loading-state" v-else>
      <a-spin size="32" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { IconLeft, IconThunderbolt, IconDownload } from '@arco-design/web-vue/es/icon'
import { appApi, type AppInfo } from '@/api'

const route = useRoute()
const appId = Number(route.params.id)

const app = ref<AppInfo | null>(null)
const targetUrl = ref('')
const updating = ref(false)
const generatingIOS = ref(false)

const loadApp = async () => {
  try {
    const res = await appApi.get(appId)
    if (res.code === 200) {
      app.value = res.data
      targetUrl.value = res.data.currentTargetUrl
    }
  } catch (error) {
    Message.error('加载应用信息失败')
  }
}

const getStatusColor = (status: string) => {
  const colors: Record<string, string> = {
    PENDING: 'gray',
    BUILDING: 'blue',
    ACTIVE: 'green',
    BANNED: 'red'
  }
  return colors[status] || 'gray'
}

const getStatusText = (status: string) => {
  const texts: Record<string, string> = {
    PENDING: '待构建',
    BUILDING: '构建中',
    ACTIVE: '正常',
    BANNED: '已封禁'
  }
  return texts[status] || status
}

const formatDate = (dateStr: string) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}

const updateUrl = async () => {
  if (!targetUrl.value.trim()) {
    Message.warning('请输入目标 URL')
    return
  }

  updating.value = true
  try {
    await appApi.updateUrl(appId, targetUrl.value)
    Message.success('URL 更新成功')
  } catch (error) {
    Message.error('更新失败')
  } finally {
    updating.value = false
  }
}

const downloadApk = () => {
  if (app.value?.apkDownloadUrl) {
    window.open(app.value.apkDownloadUrl, '_blank')
  }
}

const downloadIOS = () => {
  if (app.value?.iosConfigUrl) {
    window.open(app.value.iosConfigUrl, '_blank')
  }
}

const generateIOSConfig = async () => {
  generatingIOS.value = true
  try {
    const res = await appApi.buildIOS(appId)
    if (res.code === 200) {
      Message.success('iOS 配置生成成功')
      loadApp()
    } else {
      Message.error(res.message)
    }
  } catch (error) {
    Message.error('生成失败')
  } finally {
    generatingIOS.value = false
  }
}

onMounted(() => {
  loadApp()
})
</script>

<style scoped>
.app-detail-container {
  min-height: 100vh;
  padding: 40px;
  max-width: 900px;
  margin: 0 auto;
}

.back-btn {
  color: rgba(255, 255, 255, 0.7);
  margin-bottom: 24px;
}

.detail-content {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.info-card {
  padding: 32px;
}

.app-header {
  display: flex;
  gap: 24px;
  align-items: flex-start;
}

.app-icon {
  width: 80px;
  height: 80px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;
}

.app-icon img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.default-icon {
  font-size: 40px;
}

.app-basic {
  flex: 1;
}

.app-name {
  font-size: 28px;
  font-weight: 700;
  color: #fff;
  margin-bottom: 8px;
}

.app-uuid {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.4);
  margin-bottom: 12px;
  font-family: monospace;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 20px;
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.info-item .label {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.5);
}

.info-item .value {
  font-size: 15px;
  color: #fff;
}

.domain-card {
  padding: 32px;
}

.card-title {
  font-size: 18px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 20px;
}

.domain-form {
  display: flex;
  gap: 12px;
}

.domain-tip {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.4);
  margin-top: 12px;
}

.download-cards {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 24px;
}

.download-card {
  padding: 32px;
  text-align: center;
}

.platform-icon {
  font-size: 48px;
  margin-bottom: 16px;
}

.download-card h4 {
  font-size: 18px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 20px;
}

.loading-state {
  display: flex;
  justify-content: center;
  padding: 100px 0;
}
</style>
