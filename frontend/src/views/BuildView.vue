<template>
  <div class="build-container">
    <!-- 返回按钮 -->
    <a-button type="text" class="back-btn" @click="$router.back()">
      <template #icon><icon-left /></template>
      返回应用详情
    </a-button>

    <div class="build-panel glass-container fade-in">
      <div class="build-header">
        <h2 class="build-title">构建应用</h2>
        <div class="build-status" v-if="building">
          <span class="status-dot pulse"></span>
          <span>正在构建...</span>
        </div>
      </div>

      <!-- 构建选项 -->
      <div class="build-options" v-if="!building && !buildComplete">
        <div class="option-card" @click="startBuild('android')">
          <div class="option-icon">🤖</div>
          <div class="option-info">
            <h4>Android APK</h4>
            <p>生成可安装的 APK 文件</p>
          </div>
          <icon-right />
        </div>
        <div class="option-card" @click="startBuild('ios')">
          <div class="option-icon">🍎</div>
          <div class="option-info">
            <h4>iOS WebClip</h4>
            <p>生成 iOS 描述文件</p>
          </div>
          <icon-right />
        </div>
      </div>

      <!-- 构建终端 -->
      <div class="terminal-container" v-if="building || buildComplete">
        <div class="terminal-header">
          <div class="terminal-dots">
            <span class="dot red"></span>
            <span class="dot yellow"></span>
            <span class="dot green"></span>
          </div>
          <span class="terminal-title">构建日志</span>
        </div>
        <div class="terminal" ref="terminalRef">
          <div 
            v-for="(line, index) in logs" 
            :key="index" 
            class="terminal-line"
            :class="getLogClass(line)"
          >
            {{ line }}
          </div>
          <div v-if="building" class="cursor pulse">_</div>
        </div>
      </div>

      <!-- 构建完成 -->
      <div class="build-result" v-if="buildComplete">
        <div class="result-icon" :class="buildSuccess ? 'success' : 'error'">
          {{ buildSuccess ? '✅' : '❌' }}
        </div>
        <h3>{{ buildSuccess ? '构建成功' : '构建失败' }}</h3>
        <div class="result-actions" v-if="buildSuccess">
          <a-button type="primary" class="gradient-btn" @click="downloadResult">
            <template #icon><icon-download /></template>
            下载文件
          </a-button>
          <a-button @click="resetBuild">
            继续构建其他平台
          </a-button>
        </div>
        <div class="result-actions" v-else>
          <a-button type="primary" @click="retryBuild">
            重试
          </a-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { IconLeft, IconRight, IconDownload } from '@arco-design/web-vue/es/icon'
import { appApi, type AppInfo } from '@/api'

const route = useRoute()
const appId = Number(route.params.id)

const app = ref<AppInfo | null>(null)
const building = ref(false)
const buildComplete = ref(false)
const buildSuccess = ref(false)
const buildType = ref<'android' | 'ios'>('android')
const logs = ref<string[]>([])
const terminalRef = ref<HTMLElement>()
const downloadUrl = ref('')

let ws: WebSocket | null = null

const loadApp = async () => {
  try {
    const res = await appApi.get(appId)
    if (res.code === 200) {
      app.value = res.data
    }
  } catch (error) {
    Message.error('加载应用信息失败')
  }
}

const startBuild = async (type: 'android' | 'ios') => {
  buildType.value = type
  building.value = true
  buildComplete.value = false
  logs.value = []

  if (type === 'android') {
    await startAndroidBuild()
  } else {
    await startIOSBuild()
  }
}

const startAndroidBuild = async () => {
  try {
    // 提交构建任务
    const res = await appApi.buildAndroid(appId)
    if (res.code !== 200) {
      addLog('[ERROR] ' + res.message)
      finishBuild(false)
      return
    }

    addLog('[FlashPack] 构建任务已提交，正在连接日志服务...')

    // 连接 WebSocket
    connectWebSocket()
  } catch (error) {
    addLog('[ERROR] 提交构建任务失败')
    finishBuild(false)
  }
}

const startIOSBuild = async () => {
  try {
    addLog('[FlashPack] 开始生成 iOS 配置文件...')
    
    const res = await appApi.buildIOS(appId)
    if (res.code === 200) {
      downloadUrl.value = res.data.configUrl
      addLog('[FlashPack] ✅ iOS 配置文件生成成功!')
      addLog('[FlashPack] 下载地址: ' + res.data.configUrl)
      finishBuild(true)
    } else {
      addLog('[ERROR] ' + res.message)
      finishBuild(false)
    }
  } catch (error) {
    addLog('[ERROR] 生成 iOS 配置失败')
    finishBuild(false)
  }
}

const connectWebSocket = () => {
  if (!app.value) return

  const wsUrl = `${location.protocol === 'https:' ? 'wss:' : 'ws:'}//${location.host}/ws/build/${app.value.uuid}`
  ws = new WebSocket(wsUrl)

  ws.onopen = () => {
    addLog('[FlashPack] 已连接到构建日志服务')
  }

  ws.onmessage = (event) => {
    addLog(event.data)
    
    // 检查是否完成
    if (event.data.includes('构建成功') || event.data.includes('✅')) {
      finishBuild(true)
    } else if (event.data.includes('构建失败') || event.data.includes('❌')) {
      finishBuild(false)
    }
  }

  ws.onerror = () => {
    addLog('[ERROR] WebSocket 连接错误')
  }

  ws.onclose = () => {
    addLog('[FlashPack] 日志连接已关闭')
  }
}

const addLog = (line: string) => {
  logs.value.push(line)
  nextTick(() => {
    if (terminalRef.value) {
      terminalRef.value.scrollTop = terminalRef.value.scrollHeight
    }
  })
}

const getLogClass = (line: string) => {
  if (line.includes('ERROR') || line.includes('❌') || line.includes('失败')) {
    return 'error'
  }
  if (line.includes('✅') || line.includes('成功') || line.includes('完成')) {
    return 'success'
  }
  if (line.includes('[FlashPack]') || line.includes('[INFO]')) {
    return 'info'
  }
  return ''
}

const finishBuild = (success: boolean) => {
  building.value = false
  buildComplete.value = true
  buildSuccess.value = success

  if (ws) {
    ws.close()
    ws = null
  }

  // 刷新应用信息
  loadApp()
}

const downloadResult = () => {
  if (downloadUrl.value) {
    window.open(downloadUrl.value, '_blank')
  } else if (app.value?.apkDownloadUrl) {
    window.open(app.value.apkDownloadUrl, '_blank')
  }
}

const resetBuild = () => {
  building.value = false
  buildComplete.value = false
  logs.value = []
}

const retryBuild = () => {
  startBuild(buildType.value)
}

onMounted(() => {
  loadApp()
})

onUnmounted(() => {
  if (ws) {
    ws.close()
  }
})
</script>

<style scoped>
.build-container {
  min-height: 100vh;
  padding: 40px;
  max-width: 900px;
  margin: 0 auto;
}

.back-btn {
  color: rgba(255, 255, 255, 0.7);
  margin-bottom: 24px;
}

.build-panel {
  padding: 40px;
}

.build-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 32px;
}

.build-title {
  font-size: 28px;
  font-weight: 700;
  color: #fff;
}

.build-status {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #00d9ff;
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #00d9ff;
}

.build-options {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.option-card {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 24px;
  background: rgba(255, 255, 255, 0.05);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.3s ease;
}

.option-card:hover {
  background: rgba(255, 255, 255, 0.1);
  border-color: rgba(0, 217, 255, 0.3);
  transform: translateX(8px);
}

.option-icon {
  font-size: 40px;
}

.option-info {
  flex: 1;
}

.option-info h4 {
  font-size: 18px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 6px;
}

.option-info p {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.5);
}

.terminal-container {
  margin-bottom: 32px;
}

.terminal-header {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  background: #161b22;
  border-radius: 8px 8px 0 0;
}

.terminal-dots {
  display: flex;
  gap: 8px;
}

.dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
}

.dot.red { background: #ff5f56; }
.dot.yellow { background: #ffbd2e; }
.dot.green { background: #27c93f; }

.terminal-title {
  color: rgba(255, 255, 255, 0.5);
  font-size: 13px;
}

.terminal {
  background: #0d1117;
  border-radius: 0 0 8px 8px;
  padding: 16px;
  max-height: 400px;
  overflow-y: auto;
  font-family: 'Fira Code', monospace;
  font-size: 13px;
}

.cursor {
  color: #00d9ff;
  font-weight: bold;
}

.build-result {
  text-align: center;
  padding: 32px 0;
}

.result-icon {
  font-size: 64px;
  margin-bottom: 16px;
}

.build-result h3 {
  font-size: 24px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 24px;
}

.result-actions {
  display: flex;
  justify-content: center;
  gap: 16px;
}
</style>
