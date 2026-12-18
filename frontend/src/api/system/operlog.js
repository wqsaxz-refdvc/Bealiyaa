import request from '@/utils/request'

// 分页参数：pageNum,pageSize,module,businessType,operatorName,status,beginTime,endTime
// 注意：beginTime/endTime 必须是 ISO 格式 yyyy-MM-ddTHH:mm:ss
export function listOperLogs(params, config = {}) {
  return request({ url: '/system/operlogs', method: 'get', params, ...config })
}

export function deleteOperLog(id, config = {}) {
  return request({ url: '/system/operlogs/' + id, method: 'delete', ...config })
}
