import request from '@/utils/request'
import { getToken } from '@/utils/auth'

// 预警记录接口：路径、参数与返回结构以后端 WarnRecordController / WarnRecordQuery / WarnRecordVO / WarnRecordDetailVO 为准
export function listWarnRecords(params, config = {}) {
  return request({ url: '/warnings/records', method: 'get', params, ...config })
}

// 详情返回 WarnRecordDetailVO，含按时间升序排列的处置流水 handleLogs
export function getWarnRecord(id, config = {}) {
  return request({ url: '/warnings/records/' + id, method: 'get', ...config })
}

// 派发：data = { assigneeId, note }（承办人必须属于预警责任部门）
export function assignWarnRecord(id, data) {
  return request({ url: '/warnings/records/' + id + '/assign', method: 'post', data })
}

// 接单处理 / 提交复核 / 关闭：data = { note }（可空）
export function handleWarnRecord(id, data) {
  return request({ url: '/warnings/records/' + id + '/handle', method: 'post', data })
}

export function submitWarnReview(id, data) {
  return request({ url: '/warnings/records/' + id + '/submit-review', method: 'post', data })
}

// 复核：data = { approved: boolean, note }
export function reviewWarnRecord(id, data) {
  return request({ url: '/warnings/records/' + id + '/review', method: 'post', data })
}

export function closeWarnRecord(id, data) {
  return request({ url: '/warnings/records/' + id + '/close', method: 'post', data })
}

// 手动触发一次全量扫描。返回 WarnScanResultVO：{ totalRules, successRules, failedRules, skippedRules, createdWarnings, failedRuleCodes }
// 后端带 @RepeatSubmit(interval = 10) 与用户维度限流，重复调用会返回友好的业务错误提示
export function scanWarnings() {
  return request({ url: '/warnings/records/scan', method: 'post' })
}

// ---------- 预警规则 ----------
export function listWarnRules(params, config = {}) {
  return request({ url: '/warnings/rules', method: 'get', params, ...config })
}

export function getWarnRule(id, config = {}) {
  return request({ url: '/warnings/rules/' + id, method: 'get', ...config })
}

export function createWarnRule(data) {
  return request({ url: '/warnings/rules', method: 'post', data })
}

export function updateWarnRule(id, data) {
  return request({ url: '/warnings/rules/' + id, method: 'put', data })
}

export function deleteWarnRule(id) {
  return request({ url: '/warnings/rules/' + id, method: 'delete' })
}

// 启停：后端同时兼容查询参数 ?enabled=true 与 JSON 体 {"enabled": true}，这里用查询参数更直观
export function toggleWarnRule(id, enabled) {
  return request({ url: '/warnings/rules/' + id + '/toggle', method: 'put', params: { enabled } })
}

// ---------- SSE 实时推送 ----------
// 为什么单独拼 URL：EventSource 不支持自定义请求头，不能走 Axios 拦截器带 Authorization；
// 后端 JwtAuthenticationFilter 已支持查询参数令牌，因此直接拼接 baseURL + /warnings/stream?token=xxx
export function buildWarningStreamUrl(token = getToken()) {
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  const prefix = String(base).replace(/\/+$/, '')
  return prefix + '/warnings/stream?token=' + encodeURIComponent(token || '')
}
