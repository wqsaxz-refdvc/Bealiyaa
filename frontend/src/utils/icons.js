import * as ElementPlusIcons from '@element-plus/icons-vue'

// 收集所有 Element Plus 图标组件，供菜单图标选择器与侧边栏动态渲染使用
export const ICON_COMPONENTS = Object.fromEntries(
  Object.entries(ElementPlusIcons).filter(([name, component]) => {
    return name !== 'default' && component && (typeof component === 'object' || typeof component === 'function')
  })
)

export const ICON_NAMES = Object.keys(ICON_COMPONENTS).sort((a, b) => a.localeCompare(b))

/** 后端菜单 icon 字段是字符串，找不到或未配置时回退到 Menu 图标，避免渲染告警 */
export function resolveIcon(name, fallback = 'Menu') {
  return ICON_COMPONENTS[name] || ICON_COMPONENTS[fallback] || ICON_COMPONENTS.Document
}
