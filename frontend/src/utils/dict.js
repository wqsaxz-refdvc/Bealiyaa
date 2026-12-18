// 字典项约定：GET /system/dict/data/{typeCode} 返回 [{ code, name, value }]。
// 开发规范要求业务表主要存储英文编码 code（如 SECURITY / PENDING / HIGH），
// 但 GENDER 等「值字典」的业务表（sys_user.sex）存的是 value（0/1/2）。
// 因此匹配时先按 code 精确匹配，再回退按 value 匹配，组件无需感知这个差异。

export function matchDictItem(items, value) {
  if (!Array.isArray(items) || value === null || value === undefined || value === '') return undefined
  const target = String(value)
  return (
    items.find((item) => String(item.code) === target) ||
    items.find((item) => String(item.value) === target)
  )
}

export function getDictLabel(items, value) {
  if (value === null || value === undefined || value === '') return '-'
  const item = matchDictItem(items, value)
  return item ? item.name : String(value)
}

const TAG_RULES = [
  {
    type: 'danger',
    codes: ['HIGH', 'CRITICAL', 'URGENT', 'REJECTED', 'FAIL', 'LOST', 'ERROR'],
    labels: ['高', '紧急', '已拒绝', '失败', '丢失', '严重']
  },
  {
    type: 'success',
    codes: ['SUCCESS', 'CLOSED', 'RECEIVED', 'APPROVED', 'RESOLVED', 'RETURNED', 'IN_STOCK', 'NORMAL'],
    labels: ['正常', '已处理', '已结案', '已批准', '已接收', '已解决', '已关闭', '归还', '在库', '成功', '通过']
  },
  {
    type: 'warning',
    codes: ['PENDING', 'ASSIGNED', 'REVIEWING', 'MEDIUM', 'IMPORTANT', 'WARNING'],
    labels: ['待处理', '待审批', '待复核', '已派发', '一般', '重要', '中', '预警']
  },
  {
    type: 'primary',
    codes: ['PROCESSING', 'FILED', 'INVESTIGATING'],
    labels: ['处理中', '已立案', '侦查中', '进行中']
  }
]

/** 根据字典编码或中文名推断标签颜色，避免每个业务页重复写映射 */
export function resolveDictTagType(value, label) {
  const code = value === null || value === undefined ? '' : String(value).toUpperCase()
  const text = label === null || label === undefined ? '' : String(label)
  for (const rule of TAG_RULES) {
    if (rule.codes.includes(code) || rule.labels.includes(text)) return rule.type
  }
  return 'info'
}
