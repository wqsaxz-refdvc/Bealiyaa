export const ALL_PERMISSION = '*:*:*'
export const SUPER_ADMIN_ROLE = 'super_admin'

function normalizeRequired(required) {
  if (Array.isArray(required)) {
    return required.filter((item) => typeof item === 'string' && item.trim() !== '').map((item) => item.trim())
  }
  if (typeof required === 'string' && required.trim() !== '') return [required.trim()]
  return []
}

/**
 * 权限标识判断。支持字符串或数组（数组为「任一满足」）。
 * 后端给超级管理员的 permissions 里带 *:*:* 通配符，这里必须兼容，否则管理员看不到按钮。
 */
export function hasPermi(required, ownedPermissions = []) {
  const requiredList = normalizeRequired(required)
  if (requiredList.length === 0) return true
  const owned = Array.isArray(ownedPermissions) ? ownedPermissions : []
  if (owned.includes(ALL_PERMISSION)) return true
  return requiredList.some((item) => owned.includes(item))
}

/**
 * 角色编码判断。数组为「任一满足」；super_admin 默认拥有所有角色的入口可见性。
 */
export function hasRole(required, ownedRoles = []) {
  const requiredList = normalizeRequired(required)
  if (requiredList.length === 0) return true
  const owned = Array.isArray(ownedRoles) ? ownedRoles : []
  if (owned.includes(SUPER_ADMIN_ROLE)) return true
  return requiredList.some((item) => owned.includes(item))
}
