import request from '@/utils/request'

// 人员管理接口：路径、参数与返回结构以后端 PersonController / PersonQuery / PersonVO 为准
// 身份证号、手机号、住址由后端按 person:sensitive 权限决定明文或掩码，前端不做任何脱敏/拼接处理
export function listPersons(params, config = {}) {
  return request({ url: '/persons', method: 'get', params, ...config })
}

export function getPerson(id, config = {}) {
  return request({ url: '/persons/' + id, method: 'get', ...config })
}

export function createPerson(data) {
  return request({ url: '/persons', method: 'post', data })
}

export function updatePerson(id, data) {
  return request({ url: '/persons/' + id, method: 'put', data })
}

export function deletePerson(id) {
  return request({ url: '/persons/' + id, method: 'delete' })
}

// 导出脱敏由后端保证；返回文件流用于浏览器下载
export function exportPersons(params) {
  return request({ url: '/persons/export', method: 'get', params, responseType: 'blob', timeout: 60000 })
}
