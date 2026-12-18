import request from '@/utils/request'

// 警情管理接口：路径、参数与返回结构以后端 AlarmController / AlarmQuery / AlarmVO 为准
export function listAlarms(params, config = {}) {
  return request({ url: '/alarms', method: 'get', params, ...config })
}

// 下拉选项：返回 [{ id, title, code }]
export function listAlarmOptions(config = {}) {
  return request({ url: '/alarms/options', method: 'get', ...config })
}

export function getAlarm(id, config = {}) {
  return request({ url: '/alarms/' + id, method: 'get', ...config })
}

export function createAlarm(data) {
  return request({ url: '/alarms', method: 'post', data })
}

export function updateAlarm(id, data) {
  return request({ url: '/alarms/' + id, method: 'put', data })
}

export function deleteAlarm(id) {
  return request({ url: '/alarms/' + id, method: 'delete' })
}

// 处警/结案：data = { handleResult, close }，close=true 表示处警并直接结案
export function handleAlarm(id, data) {
  return request({ url: '/alarms/' + id + '/handle', method: 'post', data })
}

// 导出返回文件流：responseType=blob 时请求拦截器会返回完整 response，便于读取 Content-Disposition
export function exportAlarms(params) {
  return request({ url: '/alarms/export', method: 'get', params, responseType: 'blob', timeout: 60000 })
}
