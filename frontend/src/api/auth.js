import request from '@/utils/request'

// 登录接口：业务失败由登录页统一提示，这里关闭拦截器提示避免重复弹窗
export function login(data) {
  return request({ url: '/auth/login', method: 'post', data, skipAuth: true, silentError: true })
}

// 刷新令牌（request.js 内部也使用独立实例刷新；这里保留给特殊场景调用）
export function refresh(data) {
  return request({ url: '/auth/refresh', method: 'post', data, skipAuth: true, silentError: true })
}

// 登出失败不阻塞前端清理本地状态
export function logout() {
  return request({ url: '/auth/logout', method: 'post', silentError: true })
}

export function getUserInfo() {
  return request({ url: '/auth/info', method: 'get' })
}

export function getRouters() {
  return request({ url: '/auth/routers', method: 'get' })
}

export function updatePassword(data) {
  return request({ url: '/auth/password', method: 'put', data })
}
