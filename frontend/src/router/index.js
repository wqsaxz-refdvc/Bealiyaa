import { createRouter, createWebHistory } from 'vue-router'
import Layout from '@/layout/index.vue'

// 常量路由：登录、布局壳与首页、404、兜底重定向。
// 其余业务路由在登录后由 GET /auth/routers 动态注册（见 stores/permission.js）。
export const constantRoutes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', hidden: true }
  },
  {
    path: '/',
    name: 'Layout',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: '/dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '首页', icon: 'HomeFilled', affix: true }
      }
    ]
  },
  {
    path: '/404',
    name: 'NotFound',
    component: () => import('@/views/error/404.vue'),
    meta: { title: '页面不存在', hidden: true }
  }
  // 注意：不要在这里注册 /:pathMatch(.*)* 兜底路由。
  // 若常量路由阶段就有兜底重定向，直接访问或刷新 /system/user 等动态路由时会先被重定向到 /404，
  // 导航守卫拿到的 to 已经变成 /404，动态路由尚未注册就丢失了原始地址。
  // 兜底路由统一由 stores/permission.js 在动态路由注册完成后追加。
]

const router = createRouter({
  history: createWebHistory(),
  routes: constantRoutes,
  scrollBehavior: () => ({ top: 0 })
})

export default router
