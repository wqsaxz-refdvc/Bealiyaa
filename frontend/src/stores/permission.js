import { defineStore } from 'pinia'
import router from '@/router'
import { getRouters } from '@/api/auth'
import { buildSidebarMenus, buildLayoutRoutes } from '@/router/dynamic'

// 兜底路由：必须在动态路由之后注册，否则会抢先匹配尚未注册的动态路由并重定向到 /404
const CATCH_ALL_ROUTE = {
  path: '/:pathMatch(.*)*',
  name: 'CatchAll',
  redirect: '/404',
  meta: { hidden: true }
}

export const usePermissionStore = defineStore('permission', {
  state: () => ({
    routers: [],
    sidebarMenus: [],
    routesLoaded: false,
    dynamicRouteNames: []
  }),
  actions: {
    /**
     * 拉取当前用户可见菜单并注册动态路由。
     * 未实现视图的菜单会由 buildLayoutRoutes 自动映射到 error/building.vue。
     */
    async generateRoutes() {
      if (this.routesLoaded) return this.sidebarMenus
      const data = await getRouters()
      const routers = Array.isArray(data) ? data : []
      const routes = buildLayoutRoutes(routers)
      routes.forEach((route) => {
        router.addRoute('Layout', route)
        this.dynamicRouteNames.push(route.name)
      })
      // 所有业务路由注册完成后再挂兜底路由：未知地址（或刷新后的动态地址）此时才能正确区分
      if (!router.hasRoute(CATCH_ALL_ROUTE.name)) {
        router.addRoute(CATCH_ALL_ROUTE)
        this.dynamicRouteNames.push(CATCH_ALL_ROUTE.name)
      }
      this.routers = routers
      this.sidebarMenus = buildSidebarMenus(routers)
      this.routesLoaded = true
      return this.sidebarMenus
    },
    /** 退出登录或切换账号时移除动态路由，下一次进入会重新拉取 */
    resetRoutes() {
      this.dynamicRouteNames.forEach((name) => {
        if (router.hasRoute(name)) router.removeRoute(name)
      })
      this.routers = []
      this.sidebarMenus = []
      this.dynamicRouteNames = []
      this.routesLoaded = false
    }
  }
})
