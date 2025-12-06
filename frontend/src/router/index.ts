import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
    history: createWebHistory(),
    routes: [
        {
            path: '/',
            name: 'home',
            component: () => import('@/views/HomeView.vue')
        },
        {
            path: '/apps',
            name: 'apps',
            component: () => import('@/views/AppListView.vue')
        },
        {
            path: '/apps/create',
            name: 'create-app',
            component: () => import('@/views/CreateAppView.vue')
        },
        {
            path: '/apps/:id',
            name: 'app-detail',
            component: () => import('@/views/AppDetailView.vue')
        },
        {
            path: '/apps/:id/build',
            name: 'app-build',
            component: () => import('@/views/BuildView.vue')
        }
    ]
})

export default router
