<template>
  <el-button
    :type="buttonType"
    :plain="plain"
    :link="link"
    :size="size"
    :disabled="disabled"
    :loading="loading"
    :icon="icon"
    @click="handleClick"
  >
    <slot>{{ text }}</slot>
  </el-button>
</template>

<script setup>
/**
 * ConfirmButton 带二次确认的危险操作按钮
 *
 * 用法：
 *   <ConfirmButton
 *     v-has-permi="'system:user:delete'"
 *     :message="'确定删除用户「' + row.nickName + '」吗？删除后不可恢复。'"
 *     :loading="deletingId === row.id"
 *     @confirm="handleDelete(row)"
 *   >删除</ConfirmButton>
 *
 * 说明：
 * - 点击后先弹 Element Plus MessageBox，确认后才 emit('confirm')；取消/关闭静默忽略；
 * - 默认按钮样式为 danger 文字按钮（link + danger），适合放在表格操作列；
 * - 支持通过默认插槽或 text 属性设置按钮文字；其余属性（如 v-has-permi）作用于根节点 el-button。
 */
import { ElMessageBox } from 'element-plus'

defineOptions({ name: 'ConfirmButton' })

const props = defineProps({
  title: { type: String, default: '操作确认' },
  message: { type: String, default: '确定要执行该操作吗？' },
  confirmButtonText: { type: String, default: '确定' },
  cancelButtonText: { type: String, default: '取消' },
  /** 确认框图标类型：warning / error / info / success */
  type: { type: String, default: 'warning' },
  /** 按钮自身的 type */
  buttonType: { type: String, default: 'danger' },
  plain: { type: Boolean, default: false },
  link: { type: Boolean, default: true },
  size: { type: String, default: 'default' },
  disabled: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
  icon: { type: [Object, Function, String], default: undefined },
  text: { type: String, default: '' }
})

const emit = defineEmits(['confirm'])

async function handleClick() {
  if (props.disabled || props.loading) return
  try {
    await ElMessageBox.confirm(props.message, props.title, {
      confirmButtonText: props.confirmButtonText,
      cancelButtonText: props.cancelButtonText,
      type: props.type,
      closeOnClickModal: false,
      distinguishCancelAndClose: false
    })
    emit('confirm')
  } catch (error) {
    // 用户取消或关闭确认框，不视为异常
  }
}
</script>
