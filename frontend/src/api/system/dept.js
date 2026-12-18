import request from '@/utils/request'

// 参数：name（模糊）、status（'0'/'1'），返回树形 DeptVO[]
export function getDeptTree(params, config = {}) {
  return request({ url: '/system/depts/tree', method: 'get', params, ...config })
}

export function listAllDepts(config = {}) {
  return request({ url: '/system/depts/all', method: 'get', ...config })
}

// data 字段：parentId,code,name,leader,phone,sortOrder,status,shareable(1/0),remark
export function createDept(data, config = {}) {
  return request({ url: '/system/depts', method: 'post', data, ...config })
}

export function updateDept(id, data, config = {}) {
  return request({ url: '/system/depts/' + id, method: 'put', data, ...config })
}

export function deleteDept(id, config = {}) {
  return request({ url: '/system/depts/' + id, method: 'delete', ...config })
}
