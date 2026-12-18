import request from '@/utils/request'

// 物品管理接口：路径、参数与返回结构以后端 ItemController / ItemQuery / ItemVO 为准
export function listItems(params, config = {}) {
  return request({ url: '/items', method: 'get', params, ...config })
}

export function getItem(id, config = {}) {
  return request({ url: '/items/' + id, method: 'get', ...config })
}

export function createItem(data) {
  return request({ url: '/items', method: 'post', data })
}

export function updateItem(id, data) {
  return request({ url: '/items/' + id, method: 'put', data })
}

export function deleteItem(id) {
  return request({ url: '/items/' + id, method: 'delete' })
}
