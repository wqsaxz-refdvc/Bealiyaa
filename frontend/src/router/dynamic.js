// 以 src/views 为根收集所有页面组件；key 形如 ../views/system/user/index.vue
const viewModules = import.meta.glob('../views/**/*.vue')

// 兜底页同样从 glob 结果中取，避免同一模块既被静态导入又被 glob 动态导入（Vite 会告警且影响分包）
const BUILDING_VIEW_KEY = '../views/error/building.vue'
const BuildingView = viewModules[BUILDING_VIEW_KEY] || (() => import('@/views/error/building.vue'))

const viewMap = {}
Object.keys(viewModules).forEach((key) => {
  const normalized = key.replace(/^\.\.\/views\//, '').replace(/\.vue$/, '')
  viewMap[normalized] = viewModules[key]
})

const warnedComponents = new Set()

/** 把后端 component 字段规范成 views 下的相对路径（无前导斜杠、无 .vue 后缀） */
export function normalizeViewKey(component) {
  if (!component || typeof component !== 'string') return ''
  return component.trim().replace(/^\/+/, '').replace(/^views\//, '').replace(/\.vue$/, '')
}

export function hasViewComponent(component) {
  const key = normalizeViewKey(component)
  return !!key && (!!viewMap[key] || !!viewMap[key + '/index'])
}

/**
 * 动态路由的视图解析。
 * 菜单表里已经预置了警情、案件、预警等业务菜单，但对应页面可能尚未实现；
 * 找不到视图时必须回退到「功能建设中」占位页，保证不白屏、不抛错。
 */
export function resolveView(component) {
  const key = normalizeViewKey(component)
  if (key && viewMap[key]) return viewMap[key]
  if (key && viewMap[key + '/index']) return viewMap[key + '/index']
  if (!warnedComponents.has(key)) {
    warnedComponents.add(key)
    console.warn('[router] 未找到视图组件 "' + (component || '') + '"，已回退到功能建设中页面')
  }
  return BuildingView
}

function normalizePath(path, parentPath = '') {
  const raw = (path || '').trim()
  if (!raw) return ''
  let full = raw
  if (!raw.startsWith('/')) {
    const parent = (parentPath || '').replace(/\/+$/, '')
    full = (parent ? parent + '/' : '/') + raw
  }
  full = full.replace(/\/{2,}/g, '/')
  if (full.length > 1) full = full.replace(/\/+$/, '')
  return full
}

function isDirectoryNode(node) {
  return !!node && (node.component === 'Layout' || (!node.component && Array.isArray(node.children) && node.children.length > 0))
}

function isDashboardNode(node, fullPath) {
  return fullPath === '/dashboard' || node.name === 'Dashboard' || normalizeViewKey(node.component) === 'dashboard/index'
}

function buildMenuNode(node, parentPath) {
  if (!node || node.hidden) return null
  const fullPath = normalizePath(node.path, parentPath)
  const meta = node.meta || {}
  const children = Array.isArray(node.children)
    ? node.children.map((child) => buildMenuNode(child, fullPath)).filter(Boolean)
    : []

  if (isDirectoryNode(node)) {
    // 目录下所有子菜单都被隐藏时，目录本身也不展示
    if (children.length === 0) return null
    return {
      name: node.name || fullPath,
      path: fullPath,
      fullPath,
      meta: { title: meta.title || '未命名', icon: meta.icon || '' },
      children
    }
  }
  if (!fullPath) return null
  return {
    name: node.name || fullPath,
    path: fullPath,
    fullPath,
    meta: { title: meta.title || '未命名', icon: meta.icon || '' },
    children: []
  }
}

/** 生成左侧菜单树；首页是常量路由，即使后端未下发也补一个入口 */
export function buildSidebarMenus(routers = []) {
  const menus = (routers || []).map((node) => buildMenuNode(node, '')).filter(Boolean)
  if (!menus.some((item) => item.fullPath === '/dashboard')) {
    menus.unshift({
      name: 'Dashboard',
      path: '/dashboard',
      fullPath: '/dashboard',
      meta: { title: '首页', icon: 'HomeFilled' },
      children: []
    })
  }
  return menus
}

/** 在菜单树中查找当前路径的祖先链，用于顶部面包屑（如 首页 / 系统管理 / 用户管理） */
export function findMenuTrail(menus, targetPath) {
  let result = []
  const walk = (nodes, trail) => {
    for (const node of nodes || []) {
      const nextTrail = trail.concat(node)
      if (node.fullPath === targetPath) {
        result = nextTrail
        return true
      }
      if (node.children && node.children.length && walk(node.children, nextTrail)) return true
    }
    return false
  }
  walk(menus || [], [])
  return result
}

/**
 * 把后端路由树拍平成挂在 Layout 下的叶子路由。
 * 后端返回的目录节点 component='Layout'，这里不再嵌套 Layout（避免双层侧边栏），
 * 所有业务页面都作为顶层 Layout 的直接子路由，path 保持后端返回的绝对路径。
 */
export function buildLayoutRoutes(routers = []) {
  const routes = []
  const usedNames = new Set(['Layout', 'Login', 'Dashboard', 'NotFound', 'CatchAll'])
  const usedPaths = new Set(['/dashboard'])

  const walk = (nodes, parentPath) => {
    ;(nodes || []).forEach((node) => {
      if (!node) return
      const fullPath = normalizePath(node.path, parentPath)
      if (isDirectoryNode(node)) {
        if (Array.isArray(node.children) && node.children.length) walk(node.children, fullPath)
        return
      }
      // 首页已注册为常量路由，动态路由中跳过，避免重复 name/path
      if (!fullPath || isDashboardNode(node, fullPath) || usedPaths.has(fullPath)) return

      let name = node.name || ('Route_' + fullPath.replace(/[^a-zA-Z0-9]/g, '_'))
      const baseName = name
      let suffix = 1
      while (usedNames.has(name)) {
        suffix += 1
        name = baseName + '_' + suffix
      }
      usedNames.add(name)
      usedPaths.add(fullPath)

      routes.push({
        path: fullPath,
        name,
        component: resolveView(node.component),
        meta: {
          title: (node.meta && node.meta.title) || '未命名页面',
          icon: (node.meta && node.meta.icon) || '',
          hidden: !!node.hidden,
          // 记录原始 component 路径，未找到视图时占位页可展示出来方便排查
          component: node.component || ''
        }
      })
    })
  }

  walk(routers, '')
  return routes
}
