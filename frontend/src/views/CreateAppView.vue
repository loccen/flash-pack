<template>
  <div class="create-app-container">
    <!-- 返回按钮 -->
    <a-button type="text" class="back-btn" @click="$router.back()">
      <template #icon><icon-left /></template>
      返回
    </a-button>

    <div class="wizard-container glass-container fade-in">
      <h2 class="wizard-title">创建新应用</h2>

      <!-- 步骤条 -->
      <a-steps :current="currentStep" class="wizard-steps">
        <a-step>基础信息</a-step>
        <a-step>素材上传</a-step>
        <a-step>高级设置</a-step>
      </a-steps>

      <!-- 步骤内容 -->
      <div class="step-content">
        <!-- 步骤 1：基础信息 -->
        <div v-show="currentStep === 1" class="step-panel">
          <a-form :model="formData" layout="vertical">
            <a-form-item label="应用名称" required>
              <a-input 
                v-model="formData.name" 
                placeholder="输入应用名称"
                :max-length="32"
              />
            </a-form-item>
            <a-form-item label="目标 H5 地址" required>
              <a-input 
                v-model="formData.targetUrl" 
                placeholder="https://example.com/h5"
              />
              <template #extra>
                <span class="form-tip">填写需要封装的 H5 网址，必须以 http:// 或 https:// 开头</span>
              </template>
            </a-form-item>
          </a-form>
        </div>

        <!-- 步骤 2：素材上传 -->
        <div v-show="currentStep === 2" class="step-panel">
          <a-form :model="formData" layout="vertical">
            <a-form-item label="应用图标">
              <a-upload
                action="/api/upload"
                accept="image/*"
                :limit="1"
                list-type="picture-card"
                @success="handleIconUpload"
              />
              <template #extra>
                <span class="form-tip">建议尺寸：512x512 像素，PNG 格式</span>
              </template>
            </a-form-item>
            <a-form-item label="启动图">
              <a-upload
                action="/api/upload"
                accept="image/*"
                :limit="1"
                list-type="picture-card"
                @success="handleSplashUpload"
              />
              <template #extra>
                <span class="form-tip">建议尺寸：1080x1920 像素，PNG 格式</span>
              </template>
            </a-form-item>
          </a-form>
        </div>

        <!-- 步骤 3：高级设置 -->
        <div v-show="currentStep === 3" class="step-panel">
          <a-form :model="formData" layout="vertical">
            <a-form-item label="iOS 跳板域名（可选）">
              <a-input 
                v-model="formData.iosJumpDomain" 
                placeholder="jump.yourdomain.com"
              />
              <template #extra>
                <span class="form-tip">自定义 CNAME 域名用于 iOS 跳板防封，留空使用平台默认域名</span>
              </template>
            </a-form-item>
          </a-form>

          <!-- 预览信息 -->
          <div class="preview-card">
            <h4>应用信息预览</h4>
            <div class="preview-item">
              <span class="label">应用名称:</span>
              <span class="value">{{ formData.name || '-' }}</span>
            </div>
            <div class="preview-item">
              <span class="label">目标地址:</span>
              <span class="value">{{ formData.targetUrl || '-' }}</span>
            </div>
            <div class="preview-item">
              <span class="label">iOS 跳板:</span>
              <span class="value">{{ formData.iosJumpDomain || '使用平台默认' }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 操作按钮 -->
      <div class="wizard-actions">
        <a-button v-if="currentStep > 1" @click="prevStep">
          上一步
        </a-button>
        <a-button 
          v-if="currentStep < 3" 
          type="primary" 
          class="gradient-btn"
          @click="nextStep"
        >
          下一步
        </a-button>
        <a-button 
          v-if="currentStep === 3" 
          type="primary" 
          class="gradient-btn"
          :loading="loading"
          @click="submitApp"
        >
          创建应用
        </a-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { IconLeft } from '@arco-design/web-vue/es/icon'
import { appApi } from '@/api'

const router = useRouter()

const currentStep = ref(1)
const loading = ref(false)

const formData = reactive({
  name: '',
  targetUrl: '',
  iconUrl: '',
  splashUrl: '',
  iosJumpDomain: ''
})

const nextStep = () => {
  if (currentStep.value === 1) {
    if (!formData.name.trim()) {
      Message.warning('请输入应用名称')
      return
    }
    if (!formData.targetUrl.trim()) {
      Message.warning('请输入目标 H5 地址')
      return
    }
    if (!/^https?:\/\/.+/.test(formData.targetUrl)) {
      Message.warning('请输入有效的 URL 地址')
      return
    }
  }
  currentStep.value++
}

const prevStep = () => {
  currentStep.value--
}

const handleIconUpload = (response: any) => {
  formData.iconUrl = response.data?.url || ''
}

const handleSplashUpload = (response: any) => {
  formData.splashUrl = response.data?.url || ''
}

const submitApp = async () => {
  loading.value = true
  try {
    const res = await appApi.create(formData)
    if (res.code === 200) {
      Message.success('应用创建成功')
      router.push(`/apps/${res.data.id}`)
    } else {
      Message.error(res.message || '创建失败')
    }
  } catch (error) {
    Message.error('创建失败，请检查网络')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.create-app-container {
  min-height: 100vh;
  padding: 20px;
  max-width: 800px;
  margin: 0 auto;
}

.back-btn {
  color: rgba(255, 255, 255, 0.7);
  margin-bottom: 24px;
}

.wizard-container {
  padding: 40px;
}

.wizard-title {
  font-size: 28px;
  font-weight: 700;
  color: #fff;
  text-align: center;
  margin-bottom: 40px;
}

.wizard-steps {
  margin-bottom: 48px;
}

.step-content {
  min-height: 300px;
}

.step-panel {
  animation: fadeIn 0.3s ease;
}

.form-tip {
  color: rgba(255, 255, 255, 0.5);
  font-size: 12px;
}

.preview-card {
  background: rgba(0, 0, 0, 0.2);
  border-radius: 12px;
  padding: 20px;
  margin-top: 24px;
}

.preview-card h4 {
  color: #fff;
  font-size: 16px;
  margin-bottom: 16px;
}

.preview-item {
  display: flex;
  margin-bottom: 12px;
}

.preview-item .label {
  color: rgba(255, 255, 255, 0.5);
  width: 100px;
}

.preview-item .value {
  color: #fff;
  flex: 1;
  word-break: break-all;
}

.wizard-actions {
  display: flex;
  justify-content: flex-end;
  gap: 16px;
  margin-top: 40px;
  padding-top: 24px;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}
</style>
