import { defineStore } from 'pinia'

const COLLAPSE_KEY = 'sp_sidebar_collapsed'

function readCollapsed() {
  try {
    return localStorage.getItem(COLLAPSE_KEY) === '1'
  } catch (e) {
    return false
  }
}

export const useAppStore = defineStore('app', {
  state: () => ({
    sidebarCollapsed: readCollapsed()
  }),
  actions: {
    toggleSidebar() {
      this.setSidebarCollapsed(!this.sidebarCollapsed)
    },
    setSidebarCollapsed(value) {
      this.sidebarCollapsed = !!value
      try {
        localStorage.setItem(COLLAPSE_KEY, value ? '1' : '0')
      } catch (e) {
        // 存储不可用时只影响偏好持久化，不影响折叠功能
      }
    }
  }
})
