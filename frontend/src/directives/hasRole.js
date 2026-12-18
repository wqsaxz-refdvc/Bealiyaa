import { useUserStore } from '@/stores/user'
import { hasRole } from '@/utils/permission'

function removeIfDenied(el, binding) {
  const userStore = useUserStore()
  if (!hasRole(binding.value, userStore.roles)) {
    if (el.parentNode) el.parentNode.removeChild(el)
  }
}

export default {
  mounted: removeIfDenied,
  updated: removeIfDenied
}
