<template>
  <el-tag v-if="hasValue" :type="tagType" :size="size" :effect="effect" disable-transitions>
    {{ label }}
  </el-tag>
  <span v-else class="text-muted">{{ emptyText }}</span>
</template>

<script setup>
/**
 * DictTag 字典值转中文标签
 *
 * 用法：
 *   <DictTag type="ALARM_STATUS" :value="row.status" />
 *   <DictTag type="GENDER" :value="row.sex" />          // 自动兼容按 code 或 value 匹配
 *   <DictTag type="RISK_LEVEL" :value="row.riskLevel" :options="items" />
 *
 * 说明：
 * - 自动按字典项 code 匹配，匹配不到再按 value 匹配（兼容 GENDER 的 0/1/2）；
 * - 颜色由 utils/dict.js 的 resolveDictTagType 统一推断（如 HIGH → danger、CLOSED → success）；
 * - 空值显示 emptyText（默认 '-'）；未匹配到的原始值原样展示，避免信息丢失。
 */
import { computed, watch } from 'vue'
import { useDictStore } from '@/stores/dict'
import { getDictLabel, resolveDictTagType } from '@/utils/dict'

const props = defineProps({
  type: { type: String, required: true },
  value: { type: [String, Number], default: '' },
  options: { type: Array, default: null },
  size: { type: String, default: 'small' },
  effect: { type: String, default: 'light' },
  emptyText: { type: String, default: '-' }
})

const dictStore = useDictStore()

watch(
  () => props.type,
  (type) => {
    if (type && !props.options) {
      dictStore.getDict(type).catch(() => {
        // 请求层已统一提示错误，标签保持原始值
      })
    }
  },
  { immediate: true }
)

const hasValue = computed(() => props.value !== null && props.value !== undefined && props.value !== '')
const items = computed(() => props.options || dictStore.getCached(props.type))
const label = computed(() => getDictLabel(items.value, props.value))
const tagType = computed(() => resolveDictTagType(props.value, label.value))
</script>
