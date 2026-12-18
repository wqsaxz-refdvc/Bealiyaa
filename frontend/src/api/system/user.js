import request from '@/utils/request'

// 分页参数：pageNum,pageSize,username,nickName,phone,status,deptId
export function listUsers(params, config = {}) {
  return request({ url: '/system/users', method: 'get', params, ...config })
}

export function getUserOptions(config = {}) {
  return request({ url: '/system/users/options', method: 'get', ...config })
}

export function getUser(id, config = {}) {
  return request({ url: '/system/users/' + id, method: 'get', ...config })
}

export function createUser(data, config = {}) {
  return request({ url: '/system/users', method: 'post', data, ...config })
}

export function updateUser(id, data, config = {}) {
  return request({ url: '/system/users/' + id, method: 'put', data, ...config })
}

export function deleteUser(id, config = {}) {
  return request({ url: '/system/users/' + id, method: 'delete', ...config })
}

// data 结构：{ password }，长度 6-32
export function resetUserPassword(id, data, config = {}) {
  return request({ url: '/system/users/' + id + '/password/reset', method: 'put', data, ...config })
}
