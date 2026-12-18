import request from '@/utils/request'

// 分页参数：pageNum,pageSize,username,status,beginTime,endTime
// 注意：beginTime/endTime 必须是 ISO 格式 yyyy-MM-ddTHH:mm:ss
export function listLoginLogs(params, config = {}) {
  return request({ url: '/system/loginlogs', method: 'get', params, ...config })
}
