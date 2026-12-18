import request from '@/utils/request'

// 场所管理接口：路径、参数与返回结构以后端 PlaceController / PlaceQuery / PlaceVO 为准
export function listPlaces(params, config = {}) {
  return request({ url: '/places', method: 'get', params, ...config })
}

// 下拉列表（案件/警情表单的场所选择使用），返回 PlaceVO[]
export function listAllPlaces(config = {}) {
  return request({ url: '/places/all', method: 'get', ...config })
}

export function getPlace(id, config = {}) {
  return request({ url: '/places/' + id, method: 'get', ...config })
}

export function createPlace(data) {
  return request({ url: '/places', method: 'post', data })
}

export function updatePlace(id, data) {
  return request({ url: '/places/' + id, method: 'put', data })
}

export function deletePlace(id) {
  return request({ url: '/places/' + id, method: 'delete' })
}

// Excel 导入：multipart/form-data，字段名 file。
// 必须显式写 multipart/form-data，否则请求实例默认的 JSON Content-Type 会让 FormData 被序列化成 JSON
export function importPlaces(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request({
    url: '/places/import',
    method: 'post',
    data: formData,
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 60000
  })
}
