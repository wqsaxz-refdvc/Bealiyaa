import { defineStore } from 'pinia'
import { login as loginApi, logout as logoutApi, getUserInfo } from '@/api/auth'
import { getToken, getRefreshToken, setTokens, clearTokens } from '@/utils/auth'

export const useUserStore = defineStore('user', {
  state: () => ({
    accessToken: getToken(),
    refreshToken: getRefreshToken(),
    user: {},
    roles: [],
    permissions: [],
    infoLoaded: false
  }),
  getters: {
    displayName: (state) => state.user.nickName || state.user.username || '用户',
    deptName: (state) => state.user.deptName || '',
    isAdmin: (state) => state.permissions.includes('*:*:*') || state.roles.includes('super_admin')
  },
  actions: {
    /** 登录成功后立即按「记住登录状态」保存令牌 */
    async login(form) {
      const tokens = await loginApi({ username: (form.username || '').trim(), password: form.password })
      setTokens(tokens, form.remember)
      this.accessToken = tokens.accessToken
      this.refreshToken = tokens.refreshToken
      return tokens
    },
    /** GET /auth/info：返回 { user, roles, permissions }，注意 user 只有基础字段 */
    async fetchInfo() {
      const info = await getUserInfo()
      this.user = (info && info.user) || {}
      this.roles = Array.isArray(info && info.roles) ? info.roles : Array.from((info && info.roles) || [])
      this.permissions = Array.isArray(info && info.permissions) ? info.permissions : Array.from((info && info.permissions) || [])
      this.infoLoaded = true
      return info
    },
    /** 登出：即便后端登出接口失败也要清空本地会话，避免用户卡在已失效状态 */
    async logout() {
      try {
        await logoutApi()
      } catch (error) {
        // 拦截器已静默处理登出错误，这里只负责清理本地状态
      } finally {
        this.resetState()
      }
    },
    resetState() {
      clearTokens()
      this.accessToken = ''
      this.refreshToken = ''
      this.user = {}
      this.roles = []
      this.permissions = []
      this.infoLoaded = false
    }
  }
})
