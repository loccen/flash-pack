<template>
  <div class="app-list-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <h1 class="page-title">我的应用</h1>
      <a-button type="primary" class="gradient-btn" @click="$router.push('/apps/create')">
        <template #icon><icon-plus /></template>
        创建应用
      </a-button>
    </div>

    <!-- 应用列表 -->
    <div class="app-grid" v-if="apps.length > 0">
      <div 
        class="app-card glass-container fade-in" 
        v-for="app in apps" 
        :key="app.id"
        @click="$router.push(`/apps/${app.id}`)"
      >
        <div class="app-icon">
          <img v-if="app.iconUrl" :src="app.iconUrl" alt="icon" />
          <span v-else class="default-icon">📱</span>
        </div>
        <div class="app-info">
          <h3 class="app-name">{{ app.name }}</h3>
          <p class="app-url">{{ app.currentTargetUrl }}</p>
          <div class="app-meta">
            <a-tag :color="getStatusColor(app.status)">{{ getStatusText(app.status) }}</a-tag>
            <span class="build-count">构建 {{ app.buildCount }} 次</span>
          </div>
        </div>
        <div class="app-actions">
          <a-button type="text" size="small" @click.stop="$router.push(`/apps/${app.id}/build`)">
            <template #icon><icon-thunderbolt /></template>
          </a-button>
          <a-dropdown @select="handleAction($event, app)" trigger="click">
            <a-button type="text" size="small" @click.stop>
              <template #icon><icon-more /></template>
            </a-button>
            <template #content>
              <a-doption value="download-apk" :disabled="!app.apkDownloadUrl">下载 APK</a-doption>
              <a-doption value="download-ios" :disabled="!app.iosConfigUrl">下载 iOS 配置</a-doption>
              <a-doption value="delete" class="danger-option">删除</a-doption>
            </template>
          </a-dropdown>
        </div>
      </div>
    </div>

    <!-- 空状态 -->
    <div class="empty-state glass-container" v-else>
      <div class="empty-icon">📦</div>
      <h3>暂无应用</h3>
      <p>点击上方按钮创建你的第一个应用</p>
      <a-button type="primary" class="gradient-btn" @click="$router.push('/apps/create')">
        立即创建
      </a-button>
    </div>

    <!-- 分页 -->
    <div class="pagination" v-if="total > pageSize">
      <a-pagination 
        :total="total" 
        :page-size="pageSize"
        v-model:current="currentPage"
        @change="loadApps"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Message, Modal } from '@arco-design/web-vue'
import { IconPlus, IconThunderbolt, IconMore } from '@arco-design/web-vue/es/icon'
import { appApi, type AppInfo } from '@/api'

const apps = ref<AppInfo[]>([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(12)

const loadApps = async () => {
  try {
    const res = await appApi.list(currentPage.value, pageSize.value)
    if (res.code === 200) {
      apps.value = res.data.list
      total.value = res.data.total
    }
  } catch (error) {
    Message.error('加载应用列表失败')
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

const handleAction = async (action: string, app: AppInfo) => {
  if (action === 'download-apk' && app.apkDownloadUrl) {
    window.open(app.apkDownloadUrl, '_blank')
  } else if (action === 'download-ios' && app.iosConfigUrl) {
    window.open(app.iosConfigUrl, '_blank')
  } else if (action === 'delete') {
    Modal.confirm({
      title: '确认删除',
      content: `确定要删除应用「${app.name}」吗？此操作不可恢复。`,
      okButtonProps: { status: 'danger' },
      onOk: async () => {
        try {
          await appApi.delete(app.id)
          Message.success('删除成功')
          loadApps()
        } catch (error) {
          Message.error('删除失败')
        }
      }
    })
  }
}

onMounted(() => {
  loadApps()
})
</script>

<style scoped>
.app-list-container {
  min-height: 100vh;
  padding: 40px;
  max-width: 1400px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 40px;
}

.page-title {
  font-size: 32px;
  font-weight: 700;
  color: #fff;
}

.app-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(350px, 1fr));
  gap: 24px;
}

.app-card {
  display: flex;
  gap: 16px;
  cursor: pointer;
  transition: all 0.3s ease;
}

.app-card:hover {
  transform: translateY(-4px);
  border-color: rgba(0, 217, 255, 0.3);
}

.app-icon {
  width: 64px;
  height: 64px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
}

.app-icon img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.default-icon {
  font-size: 32px;
}

.app-info {
  flex: 1;
  min-width: 0;
}

.app-name {
  font-size: 18px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 6px;
}

.app-url {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.5);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: 10px;
}

.app-meta {
  display: flex;
  align-items: center;
  gap: 12px;
}

.build-count {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.4);
}

.app-actions {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.empty-state {
  text-align: center;
  padding: 80px 40px;
  max-width: 400px;
  margin: 80px auto;
}

.empty-icon {
  font-size: 64px;
  margin-bottom: 24px;
}

.empty-state h3 {
  font-size: 20px;
  font-weight: 600;
  color: #fff;
  margin-bottom: 12px;
}

.empty-state p {
  color: rgba(255, 255, 255, 0.5);
  margin-bottom: 24px;
}

.pagination {
  display: flex;
  justify-content: center;
  margin-top: 40px;
}

.danger-option {
  color: #f53f3f;
}
</style>
