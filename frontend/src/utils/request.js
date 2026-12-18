import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getToken, getRefreshToken, setTokens, clearTokens } from './auth'

const BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api'
const TIMEOUT = 20000

const service = axios.create({
  baseURL: BASE_URL,
  timeout: TIMEOUT,
  headers: { 'Content-Type': 'application/json;charset=utf-8' }
})

// 刷新令牌使用独立实例：不挂业务拦截器，避免刷新接口自身 401 时递归刷新
const refreshClient = axios.create({
  baseURL: BASE_URL,
  timeout: TIMEOUT,
  headers: { 'Content-Type': 'application/json;charset=utf-8' }
})

const recentMessages = new Map()
let refreshPromise = null
let sessionExpiredHandled = false

const STATUS_MESSAGES = {
  400: '请求参数错误',
  403: '没有访问权限',
  404: '请求的资源不存在',
  405: '请求方法不支持',
  409: '数据冲突',
  429: '请求过于频繁，请稍后再试',
  500: '服务器繁忙，请稍后再试'
}

/** 同一错误在 1.5 秒内只弹一次，避免并发请求同时失败时刷屏 */
export function notifyError(message, force = false) {
  const text = message || '操作失败，请稍后重试'
  const now = Date.now()
  if (!force && now - (recentMessages.get(text) || 0) < 1500) return
  recentMessages.set(text, now)
  if (recentMessages.size > 50) {
    recentMessages.forEach((time, key) => {
      if (now - time > 5000) recentMessages.delete(key)
    })
  }
  ElMessage({ type: 'error', message: text, duration: 3500, showClose: true, grouping: true })
}

function createApiError(payload, status) {
  const error = new Error((payload && payload.message) || '请求失败')
  error.code = payload && payload.code
  error.status = status
  error.data = payload && payload.data
  return error
}

function cleanParams(params) {
  if (!params || typeof params !== 'object') return params
  const cleaned = {}
  Object.keys(params).forEach((key) => {
    const value = params[key]
    if (value === '' || value === null || value === undefined) return
    if (Array.isArray(value) && value.length === 0) return
    cleaned[key] = typeof value === 'string' ? value.trim() : value
  })
  return cleaned
}

function redirectToLogin() {
  if (sessionExpiredHandled) return
  sessionExpiredHandled = true
  clearTokens()
  if (typeof window === 'undefined') return
  if (window.location.pathname === '/login') return
  const current = window.location.pathname + window.location.search
  const redirect = encodeURIComponent(current && current !== '/' ? current : '/dashboard')
  window.location.href = '/login?redirect=' + redirect
}

function expireSession(error) {
  clearTokens()
  notifyError('登录状态已过期，请重新登录')
  redirectToLogin()
  return Promise.reject(error)
}

async function refreshAccessToken() {
  const refreshToken = getRefreshToken()
  if (!refreshToken) throw new Error('缺少刷新令牌')
  const response = await refreshClient.post('/auth/refresh', { refreshToken })
  const body = response.data
  if (!body || body.code !== 200 || !body.data || !body.data.accessToken) {
    throw createApiError(body || { message: '刷新令牌失败' }, response.status)
  }
  // 不传 remember：刷新时沿用登录阶段的存储位置（localStorage 或 sessionStorage）
  setTokens(body.data)
  return body.data.accessToken
}

/**
 * 401 统一处理：
 * - 并发请求共用同一个 refreshPromise，刷新令牌只消费一次（后端刷新令牌是一次性轮换的）；
 * - 刷新成功后给原请求带上新令牌并重放一次（_retry 标记防止死循环）；
 * - 刷新失败才清空令牌、提示一次并跳转登录页。
 */
function handleUnauthorized(config, error) {
  const cfg = config || {}
  if (cfg.skipAuth) return Promise.reject(error)
  if (cfg._retry) return expireSession(error)
  if (!getRefreshToken()) return expireSession(error)

  cfg._retry = true
  if (!refreshPromise) {
    refreshPromise = refreshAccessToken()
      .then((accessToken) => {
        sessionExpiredHandled = false
        return accessToken
      })
      .finally(() => {
        refreshPromise = null
      })
  }

  return refreshPromise
    .then((accessToken) => {
      cfg.headers = cfg.headers || {}
      if (typeof cfg.headers.set === 'function') cfg.headers.set('Authorization', 'Bearer ' + accessToken)
      else cfg.headers.Authorization = 'Bearer ' + accessToken
      return service(cfg)
    })
    .catch((refreshError) => {
      // 多个请求共用一个失败的刷新 Promise，这里只允许第一个执行过期处理；notifyError 内部还有去重兜底
      if (!sessionExpiredHandled) {
        clearTokens()
        notifyError('登录状态已过期，请重新登录')
        redirectToLogin()
      }
      const err = refreshError instanceof Error ? refreshError : new Error('登录状态已过期，请重新登录')
      return Promise.reject(err)
    })
}

service.interceptors.request.use(
  (config) => {
    if (config.params) config.params = cleanParams(config.params)
    const token = getToken()
    if (token && !config.skipAuth) {
      config.headers = config.headers || {}
      if (typeof config.headers.set === 'function') config.headers.set('Authorization', 'Bearer ' + token)
      else config.headers.Authorization = 'Bearer ' + token
    }
    return config
  },
  (error) => Promise.reject(error)
)

service.interceptors.response.use(
  (response) => {
    const config = response.config || {}
    // 文件流返回完整 response，调用方需要读取 Content-Disposition 等响应头
    if (config.responseType === 'blob' || config.responseType === 'arraybuffer') return response

    const body = response.data
    if (body && typeof body === 'object' && Object.prototype.hasOwnProperty.call(body, 'code')) {
      if (body.code === 200) return body.data
      const apiError = createApiError(body, response.status)
      if (body.code === 401) return handleUnauthorized(config, apiError)
      if (!config.silentError) notifyError(body.message)
      return Promise.reject(apiError)
    }
    return body
  },
  (error) => {
    const config = error.config || {}
    if (axios.isCancel(error)) return Promise.reject(error)

    const response = error.response
    if (!response) {
      const message = error.code === 'ECONNABORTED'
        ? '请求超时，请检查网络后重试'
        : '无法连接到服务器，请检查网络或后端服务'
      if (!config.silentError) notifyError(message)
      const netError = new Error(message)
      netError.code = error.code
      return Promise.reject(netError)
    }

    const status = response.status
    const body = response.data
    const apiError = createApiError(body, status)
    if (!apiError.message || apiError.message === '请求失败') {
      apiError.message = STATUS_MESSAGES[status] || ('请求失败（HTTP ' + status + '）')
    }

    if (status === 401) return handleUnauthorized(config, apiError)
    if (!config.silentError) notifyError(apiError.message)
    return Promise.reject(apiError)
  }
)

export default service
