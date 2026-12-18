import request from '@/utils/request'

// 数据共享接口：路径、参数与返回结构以后端 ShareController / ShareQuery / ShareApplyRequest / ShareApproveRequest / ShareRecordVO 为准
export function listShares(params, config = {}) {
  return request({ url: '/shares', method: 'get', params, ...config })
}

export function getShare(id, config = {}) {
  return request({ url: '/shares/' + id, method: 'get', ...config })
}

// data = { toDeptId, dataType, dataIds, reason, expireHours }
export function createShare(data) {
  return request({ url: '/shares', method: 'post', data })
}

// 审批：data = { approved: boolean, note: string }
export function approveShare(id, data) {
  return request({ url: '/shares/' + id + '/approve', method: 'put', data })
}

// 接收方确认接收（仅接收部门可调用）
export function receiveShare(id) {
  return request({ url: '/shares/' + id + '/receive', method: 'put' })
}

// 共享数据快照（脱敏；仅共享双方可见且未过期，后端在状态不允许时会返回明确业务提示）
export function getShareData(id, config = {}) {
  return request({ url: '/shares/' + id + '/data', method: 'get', ...config })
}

// ---------- 发起共享时加载候选数据的只读辅助接口 ----------
// 为什么直接在这里声明：候选数据来自各业务模块的列表接口，但这些 api 文件由其他同事维护，
// 为避免跨模块依赖变动，这里只复用后端已稳定的只读 GET 路径；调用方均传 silentError 做权限降级。
export function listAlarmOptionsForShare(config = {}) {
  return request({ url: '/alarms/options', method: 'get', ...config })
}

export function listPlaceAllForShare(config = {}) {
  return request({ url: '/places/all', method: 'get', ...config })
}

export function listCaseCandidates(params, config = {}) {
  return request({ url: '/cases', method: 'get', params, ...config })
}

export function listPersonCandidates(params, config = {}) {
  return request({ url: '/persons', method: 'get', params, ...config })
}

export function listItemCandidates(params, config = {}) {
  return request({ url: '/items', method: 'get', params, ...config })
}
