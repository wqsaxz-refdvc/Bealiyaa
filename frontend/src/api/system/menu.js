import request from '@/utils/request'

// 参数：name（模糊）、status（'0'/'1'），返回树形 MenuVO[]
export function getMenuTree(params, config = {}) {
  return request({ url: '/system/menus/tree', method: 'get', params, ...config })
}

// data 字段：parentId,name,sortOrder,menuType('M'/'C'/'F'),path,component,visible('0'/'1'),icon,perms,status,remark
export function createMenu(data, config = {}) {
  return request({ url: '/system/menus', method: 'post', data, ...config })
}

export function updateMenu(id, data, config = {}) {
  return request({ url: '/system/menus/' + id, method: 'put', data, ...config })
}

export function deleteMenu(id, config = {}) {
  return request({ url: '/system/menus/' + id, method: 'delete', ...config })
}
