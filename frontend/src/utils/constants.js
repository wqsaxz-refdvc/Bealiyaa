// 后端状态字段统一约定：'0' 正常/成功，'1' 停用/失败（见 CommonConstants）
export const STATUS_OPTIONS = [
  { label: '正常', value: '0' },
  { label: '停用', value: '1' }
]

export const LOG_STATUS_OPTIONS = [
  { label: '成功', value: '0' },
  { label: '失败', value: '1' }
]

export const DATA_SCOPE_OPTIONS = [
  { value: '1', label: '全部数据', desc: '可查看全部部门的数据' },
  { value: '2', label: '本部门数据', desc: '仅可查看本部门的数据' },
  { value: '3', label: '本部门及以下数据', desc: '可查看本部门及所有下级部门的数据' },
  { value: '4', label: '仅本人数据', desc: '仅可查看本人经办或创建的数据' },
  { value: '5', label: '自定义部门数据', desc: '可查看指定部门的数据' }
]

export const DATA_SCOPE_LABEL_MAP = DATA_SCOPE_OPTIONS.reduce((map, item) => {
  map[item.value] = item.label
  return map
}, {})

export const MENU_TYPE_OPTIONS = [
  { label: '目录', value: 'M' },
  { label: '菜单', value: 'C' },
  { label: '按钮', value: 'F' }
]

export const MENU_TYPE_LABEL_MAP = {
  M: '目录',
  C: '菜单',
  F: '按钮'
}

export const MENU_TYPE_TAG_MAP = {
  M: 'warning',
  C: 'primary',
  F: 'info'
}

// 与后端 com.smartpolice.common.enums.BusinessType 保持一致
export const BUSINESS_TYPE_OPTIONS = [
  { label: '新增', value: 'INSERT' },
  { label: '修改', value: 'UPDATE' },
  { label: '删除', value: 'DELETE' },
  { label: '查询', value: 'QUERY' },
  { label: '导出', value: 'EXPORT' },
  { label: '导入', value: 'IMPORT' },
  { label: '授权', value: 'GRANT' },
  { label: '处置', value: 'HANDLE' },
  { label: '其他', value: 'OTHER' }
]

export const BUSINESS_TYPE_LABEL_MAP = BUSINESS_TYPE_OPTIONS.reduce((map, item) => {
  map[item.value] = item.label
  return map
}, {})

export const PAGE_SIZES = [10, 20, 50, 100]
