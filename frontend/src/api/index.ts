import axios from 'axios'

const api = axios.create({
    baseURL: '/api',
    timeout: 30000,
    headers: {
        'Content-Type': 'application/json'
    }
})

// 请求拦截器
api.interceptors.request.use(
    (config) => {
        const token = localStorage.getItem('token')
        if (token) {
            config.headers.Authorization = `Bearer ${token}`
        }
        return config
    },
    (error) => {
        return Promise.reject(error)
    }
)

// 响应拦截器
api.interceptors.response.use(
    (response) => {
        return response.data
    },
    (error) => {
        console.error('API Error:', error)
        return Promise.reject(error)
    }
)

export interface AppInfo {
    id: number
    uuid: string
    name: string
    iconUrl: string
    splashUrl: string
    packageName: string
    currentTargetUrl: string
    iosJumpDomain: string
    status: string
    buildCount: number
    apkDownloadUrl: string
    iosConfigUrl: string
    lastBuildAt: string
    createdAt: string
}

export interface CreateAppRequest {
    name: string
    targetUrl: string
    iconUrl?: string
    splashUrl?: string
    iosJumpDomain?: string
}

export interface ApiResponse<T> {
    code: number
    message: string
    data: T
}

// 应用 API
export const appApi = {
    // 创建应用
    create(data: CreateAppRequest): Promise<ApiResponse<AppInfo>> {
        return api.post('/apps', data)
    },

    // 获取应用列表
    list(page = 1, size = 10): Promise<ApiResponse<{ list: AppInfo[], total: number }>> {
        return api.get('/apps', { params: { page, size } })
    },

    // 获取应用详情
    get(appId: number): Promise<ApiResponse<AppInfo>> {
        return api.get(`/apps/${appId}`)
    },

    // 更新目标 URL
    updateUrl(appId: number, url: string): Promise<ApiResponse<void>> {
        return api.put(`/apps/${appId}/url`, null, { params: { url } })
    },

    // 触发 Android 构建
    buildAndroid(appId: number): Promise<ApiResponse<{ taskId: number }>> {
        return api.post(`/apps/${appId}/build/android`)
    },

    // 生成 iOS 配置
    buildIOS(appId: number): Promise<ApiResponse<{ configUrl: string }>> {
        return api.post(`/apps/${appId}/build/ios`)
    },

    // 删除应用
    delete(appId: number): Promise<ApiResponse<void>> {
        return api.delete(`/apps/${appId}`)
    }
}

export default api
