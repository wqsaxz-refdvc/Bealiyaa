import router from './index'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { getToken, clearTokens } from '@/utils/auth'

const WHITE_LIST = ['/login', '/404']
const APP_TITLE = import.meta.env.VITE_APP_TITLE || '智慧公安综合管理系统'

function safeRedirect(raw) {
  if (typeof raw !== 'string') return '/dashboard'
  // 只接受站内绝对路径，避免 //evil.com 之类的开放重定向
  if (!raw.startsWith('/') || raw.startsWith('//')) return '/dashboard'
  if (raw === '/login' || raw === '/404' || raw === '/') return '/dashboard'
  return raw
}

export function setupRouterGuard() {
  router.beforeEach(async (to, from, next) => {
    const userStore = useUserStore()
    const permissionStore = usePermissionStore()
    const token = getToken()

    if (!token) {
      if (WHITE_LIST.includes(to.path)) return next()
      return next({
        path: '/login',
        query: to.fullPath && to.fullPath !== '/' ? { redirect: to.fullPath } : {}
      })
    }

    if (to.path === '/login') return next({ path: '/dashboard' })

    // 刷新页面或直接输入地址时，先补齐用户信息与动态路由，再重新进入目标地址
    if (!permissionStore.routesLoaded) {
      try {
        if (!userStore.infoLoaded) await userStore.fetchInfo()
        await permissionStore.generateRoutes()
        return next({ ...to, replace: true })
      } catch (error) {
        permissionStore.resetRoutes()
        userStore.resetState()
        clearTokens()
        return next({ path: '/login', query: { redirect: safeRedirect(to.fullPath) } })
      }
    }
    return next()
  })

  router.afterEach((to) => {
    const title = to.meta && to.meta.title
    document.title = title ? title + ' - ' + APP_TITLE : APP_TITLE
  })
}

export { safeRedirect }
