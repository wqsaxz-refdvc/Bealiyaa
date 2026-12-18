import request from '@/utils/request'

// 案件管理接口：路径、参数与返回结构以后端 CaseController / CaseQuery / CaseVO 为准
export function listCases(params, config = {}) {
  return request({ url: '/cases', method: 'get', params, ...config })
}

export function getCase(id, config = {}) {
  return request({ url: '/cases/' + id, method: 'get', ...config })
}

export function createCase(data) {
  return request({ url: '/cases', method: 'post', data })
}

export function updateCase(id, data) {
  return request({ url: '/cases/' + id, method: 'put', data })
}

export function deleteCase(id) {
  return request({ url: '/cases/' + id, method: 'delete' })
}

// 覆盖式保存关联人员：请求体是原始 JSON 数组 [{ personId, roleType, remark }]，空数组表示清空
export function saveCasePersons(id, persons) {
  return request({ url: '/cases/' + id + '/persons', method: 'put', data: persons })
}

export function closeCase(id) {
  return request({ url: '/cases/' + id + '/close', method: 'post' })
}

// 导出权限在后端为 case:query（CaseController#export），导出返回文件流
export function exportCases(params) {
  return request({ url: '/cases/export', method: 'get', params, responseType: 'blob', timeout: 60000 })
}
