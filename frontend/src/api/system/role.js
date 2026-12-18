import request from '@/utils/request'

// 分页参数：pageNum,pageSize,keyword,status
export function listRoles(params, config = {}) {
  return request({ url: '/system/roles', method: 'get', params, ...config })
}

export function listAllRoles(config = {}) {
  return request({ url: '/system/roles/all', method: 'get', ...config })
}

export function getRole(id, config = {}) {
  return request({ url: '/system/roles/' + id, method: 'get', ...config })
}

export function getRoleMenuIds(id, config = {}) {
  return request({ url: '/system/roles/' + id + '/menu-ids', method: 'get', ...config })
}

export function getRoleDeptIds(id, config = {}) {
  return request({ url: '/system/roles/' + id + '/dept-ids', method: 'get', ...config })
}

// data 字段：code,name,dataScope('1'-'5'),sortOrder,status,remark,menuIds,deptIds
export function createRole(data, config = {}) {
  return request({ url: '/system/roles', method: 'post', data, ...config })
}

export function updateRole(id, data, config = {}) {
  return request({ url: '/system/roles/' + id, method: 'put', data, ...config })
}

export function deleteRole(id, config = {}) {
  return request({ url: '/system/roles/' + id, method: 'delete', ...config })
}
