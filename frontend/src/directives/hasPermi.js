import { useUserStore } from '@/stores/user'
import { hasPermi } from '@/utils/permission'

function removeIfDenied(el, binding) {
  const userStore = useUserStore()
  if (!hasPermi(binding.value, userStore.permissions)) {
    // 无权限直接移除节点，而不是隐藏，避免被查看元素或绕过点击
    if (el.parentNode) el.parentNode.removeChild(el)
  }
}

export default {
  mounted: removeIfDenied,
  updated: removeIfDenied
}
