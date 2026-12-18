import request from '@/utils/request'

// 驾驶舱与统计分析接口：路径、参数与返回结构以后端 DashboardController / AnalysisController 及各 VO 为准
export function getDashboardOverview(config = {}) {
  return request({ url: '/dashboard/overview', method: 'get', ...config })
}

// 手动刷新统计缓存：后端 5 秒内只允许 1 次（RateLimit），重复调用会返回「缓存刷新过于频繁，请稍后再试」
export function refreshDashboard() {
  return request({ url: '/dashboard/refresh', method: 'post' })
}

// 警情类型分布：params = { beginTime, endTime }，返回 [{ name: ALARM_TYPE 编码, value }]
export function getAlarmTypeDist(params, config = {}) {
  return request({ url: '/analysis/alarm-type', method: 'get', params, ...config })
}

// 案件状态分布（后端无时间参数），返回 [{ name: CASE_STATUS 编码, value }]
export function getCaseStatusDist(config = {}) {
  return request({ url: '/analysis/case-status', method: 'get', ...config })
}

// 月度警情趋势：params = { months }，返回 [{ date: yyyy-MM, count }]
export function getMonthlyTrend(params, config = {}) {
  return request({ url: '/analysis/monthly-trend', method: 'get', params, ...config })
}

// 人员类别分布（后端无时间参数），返回 [{ name: PERSON_TYPE 编码, value }]
export function getPersonTypeDist(config = {}) {
  return request({ url: '/analysis/person-type', method: 'get', ...config })
}

// 场所风险分布（后端无时间参数），返回 [{ name: RISK_LEVEL 编码, value }]
export function getPlaceRiskDist(config = {}) {
  return request({ url: '/analysis/place-risk', method: 'get', ...config })
}

// 各部门警情数：params = { beginTime, endTime }，返回 [{ name: 部门名称, value }]
export function getDeptAlarmDist(params, config = {}) {
  return request({ url: '/analysis/dept-alarm', method: 'get', params, ...config })
}

// 综合报表：params = { beginTime, endTime, granularity(DAY/WEEK/MONTH) }
export function getReportOverview(params, config = {}) {
  return request({ url: '/analysis/report/overview', method: 'get', params, ...config })
}
