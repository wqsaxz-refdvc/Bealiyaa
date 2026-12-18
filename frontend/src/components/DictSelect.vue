<template>
  <el-select
    v-bind="$attrs"
    :model-value="modelValue"
    :placeholder="placeholder"
    :clearable="clearable"
    :filterable="filterable"
    :multiple="multiple"
    :disabled="disabled"
    :size="size"
    :loading="loading"
    class="dict-select"
    @update:model-value="handleUpdate"
    @change="handleChange"
  >
    <el-option
      v-for="(item, index) in options"
      :key="item.code || index"
      :label="item.name"
      :value="item[valueField]"
    />
  </el-select>
</template>

<script setup>
/**
 * DictSelect 字典下拉选择器
 *
 * 用法：
 *   <DictSelect v-model="query.alarmType" type="ALARM_TYPE" placeholder="警情类型" style="width: 160px" />
 *   <DictSelect v-model="form.sex" type="GENDER" value-field="value" :clearable="false" />
 *
 * 说明：
 * - 默认绑定字典项的 code（后端业务表主要存英文编码，如 SECURITY / PENDING / HIGH）；
 * - GENDER 这类「值字典」存的是 value（0/1/2），传 value-field="value"；
 * - 字典由 Pinia dict store 统一缓存并合并并发请求，不需要页面重复请求；
 * - 未声明的属性（style / class / collapse-tags 等）会透传给内部 el-select。
 */
import { computed, ref, watch } from 'vue'
import { useDictStore } from '@/stores/dict'

defineOptions({ name: 'DictSelect', inheritAttrs: false })

const props = defineProps({
  modelValue: { type: [String, Number, Array], default: undefined },
  /** 字典类型编码，如 ALARM_TYPE、GENDER */
  type: { type: String, required: true },
  /** 绑定字段：code（默认，业务编码）或 value（值字典） */
  valueField: { type: String, default: 'code' },
  /** 外部直接传入选项时使用（绕过字典请求），结构同 [{ code, name, value }] */
  options: { type: Array, default: null },
  placeholder: { type: String, default: '请选择' },
  clearable: { type: Boolean, default: true },
  filterable: { type: Boolean, default: true },
  multiple: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
  size: { type: String, default: 'default' }
})

const emit = defineEmits(['update:modelValue', 'change'])
const dictStore = useDictStore()
const loading = ref(false)

const options = computed(() => props.options || dictStore.getCached(props.type))

async function loadDict() {
  if (props.options) return
  loading.value = true
  try {
    await dictStore.getDict(props.type)
  } catch (error) {
    // 错误提示由请求拦截器统一处理，这里保持空选项即可
  } finally {
    loading.value = false
  }
}

watch(() => props.type, () => loadDict(), { immediate: true })

function handleUpdate(value) {
  emit('update:modelValue', value)
}

function handleChange(value) {
  emit('change', value)
}
</script>
