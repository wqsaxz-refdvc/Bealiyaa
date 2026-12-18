// 令牌存取工具。
// 为什么同时使用 localStorage 与 sessionStorage：
// 勾选「记住登录状态」时令牌写入 localStorage（关闭浏览器后仍保留）；
// 未勾选时只写入 sessionStorage（关闭标签页即失效）。

const ACCESS_KEY = 'sp_access_token'
const REFRESH_KEY = 'sp_refresh_token'
const REMEMBER_KEY = 'sp_remember'

function safeGet(storage, key) {
  try {
    return storage.getItem(key) || ''
  } catch (e) {
    return ''
  }
}

function safeSet(storage, key, value) {
  try {
    if (value) storage.setItem(key, value)
    else storage.removeItem(key)
  } catch (e) {
    // 隐私模式或存储配额不足时忽略，内存中的 Pinia 状态仍可支撑本次会话
    console.warn('[auth] 写入本地存储失败:', e)
  }
}

export function getRemember() {
  try {
    return localStorage.getItem(REMEMBER_KEY) !== '0'
  } catch (e) {
    return true
  }
}

/**
 * 保存令牌。
 * @param {{accessToken?: string, refreshToken?: string}} tokens 后端 TokenVO
 * @param {boolean} [remember] 不传时沿用用户上次登录时的选择（刷新令牌场景必须沿用）
 */
export function setTokens(tokens, remember) {
  const accessToken = (tokens && tokens.accessToken) || ''
  const refreshToken = (tokens && tokens.refreshToken) || ''
  const persist = remember === undefined ? getRemember() : !!remember

  if (remember !== undefined) {
    safeSet(localStorage, REMEMBER_KEY, persist ? '1' : '0')
  }

  const target = persist ? localStorage : sessionStorage
  const other = persist ? sessionStorage : localStorage
  safeSet(other, ACCESS_KEY, '')
  safeSet(other, REFRESH_KEY, '')
  safeSet(target, ACCESS_KEY, accessToken)
  safeSet(target, REFRESH_KEY, refreshToken)
}

export function getToken() {
  return safeGet(localStorage, ACCESS_KEY) || safeGet(sessionStorage, ACCESS_KEY)
}

export function getRefreshToken() {
  return safeGet(localStorage, REFRESH_KEY) || safeGet(sessionStorage, REFRESH_KEY)
}

export function clearTokens() {
  safeSet(localStorage, ACCESS_KEY, '')
  safeSet(localStorage, REFRESH_KEY, '')
  safeSet(sessionStorage, ACCESS_KEY, '')
  safeSet(sessionStorage, REFRESH_KEY, '')
}

export function isLoggedIn() {
  return !!getToken()
}
