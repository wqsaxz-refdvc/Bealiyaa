import request from '@/utils/request'

// 分页参数：pageNum,pageSize,keyword,status
export function listDictTypes(params, config = {}) {
  return request({ url: '/system/dict/types', method: 'get', params, ...config })
}

export function listAllDictTypes(config = {}) {
  return request({ url: '/system/dict/types/all', method: 'get', ...config })
}

export function getDictItemsByTypeId(typeId, config = {}) {
  return request({ url: '/system/dict/types/' + typeId + '/items', method: 'get', ...config })
}

// 按字典编码取启用中的字典项，登录即可访问；返回 [{ code, name, value }]
export function getDictData(typeCode, config = {}) {
  return request({ url: '/system/dict/data/' + typeCode, method: 'get', ...config })
}

// data 字段：code,name,sortOrder,status,remark
export function createDictType(data, config = {}) {
  return request({ url: '/system/dict/types', method: 'post', data, ...config })
}

export function updateDictType(id, data, config = {}) {
  return request({ url: '/system/dict/types/' + id, method: 'put', data, ...config })
}

export function deleteDictType(id, config = {}) {
  return request({ url: '/system/dict/types/' + id, method: 'delete', ...config })
}

// data 字段：dictTypeId,code,name,value,sortOrder,status,remark
export function createDictItem(data, config = {}) {
  return request({ url: '/system/dict/items', method: 'post', data, ...config })
}

export function updateDictItem(id, data, config = {}) {
  return request({ url: '/system/dict/items/' + id, method: 'put', data, ...config })
}

export function deleteDictItem(id, config = {}) {
  return request({ url: '/system/dict/items/' + id, method: 'delete', ...config })
}
