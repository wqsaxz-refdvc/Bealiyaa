import dayjs from 'dayjs'

export const DATE_TIME_FORMAT = 'YYYY-MM-DD HH:mm:ss'
/** 后端 LocalDateTime 查询参数实测只接受 ISO 格式（不能带空格），统一用这个格式提交 */
export const QUERY_DATE_TIME_FORMAT = 'YYYY-MM-DDTHH:mm:ss'

export function formatDateTime(value, pattern = DATE_TIME_FORMAT) {
  if (value === null || value === undefined || value === '') return '-'
  const date = dayjs(value)
  return date.isValid() ? date.format(pattern) : String(value)
}

export function formatDate(value) {
  return formatDateTime(value, 'YYYY-MM-DD')
}

/** 把日期值转成后端可绑定的 LocalDateTime 查询参数，无效值返回 undefined（会被请求层剔除） */
export function toQueryDateTime(value) {
  if (!value) return undefined
  const date = dayjs(value)
  return date.isValid() ? date.format(QUERY_DATE_TIME_FORMAT) : undefined
}

export function formatMoney(value, decimals = 2) {
  if (value === null || value === undefined || value === '') return '-'
  const num = Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toLocaleString('zh-CN', {
    minimumFractionDigits: decimals,
    maximumFractionDigits: decimals
  })
}

export function formatNumber(value) {
  if (value === null || value === undefined || value === '') return '-'
  const num = Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toLocaleString('zh-CN')
}

export function formatDuration(value) {
  if (value === null || value === undefined || value === '') return '-'
  return value + ' ms'
}

/** 日志里的入参/出参可能是 JSON 字符串，展示前尽量格式化，解析失败就原样展示 */
export function formatJson(value) {
  if (value === null || value === undefined || value === '') return '-'
  if (typeof value !== 'string') {
    try {
      return JSON.stringify(value, null, 2)
    } catch (e) {
      return String(value)
    }
  }
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch (e) {
    return value
  }
}

export function formatEmpty(value, empty = '-') {
  return value === null || value === undefined || value === '' ? empty : value
}
