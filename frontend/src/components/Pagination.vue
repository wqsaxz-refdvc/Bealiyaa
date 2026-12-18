<template>
  <div v-if="total > 0 || showWhenEmpty" class="pagination-wrap">
    <el-pagination
      :current-page="pageNum"
      :page-size="pageSize"
      :page-sizes="pageSizes"
      :total="total"
      :layout="layout"
      :background="background"
      :disabled="disabled"
      @size-change="handleSizeChange"
      @current-change="handleCurrentChange"
    />
  </div>
</template>

<script setup>
/**
 * Pagination 分页组件（字段与后端 PageQuery / PageResult 对齐）
 *
 * 后端约定：
 *   请求：pageNum（从 1 开始）、pageSize（1-200）
 *   响应：PageResult = { records, total, pageNum, pageSize, hasNext }
 *
 * 用法：
 *   <Pagination
 *     v-model:page-num="query.pageNum"
 *     v-model:page-size="query.pageSize"
 *     :total="total"
 *     @change="fetchList"
 *   />
 *
 * 说明：
 * - 修改每页条数时自动回到第 1 页；
 * - 只在用户操作分页时触发一次 change({ pageNum, pageSize })，父组件在 change 里重新请求即可；
 * - 内部对「切换 pageSize 引起的页码重置」做了去重，避免一次操作触发两次请求。
 */
import { nextTick } from 'vue'
import { PAGE_SIZES } from '@/utils/constants'

defineOptions({ name: 'Pagination' })

const props = defineProps({
  pageNum: { type: Number, default: 1 },
  pageSize: { type: Number, default: 10 },
  total: { type: Number, default: 0 },
  pageSizes: { type: Array, default: () => PAGE_SIZES },
  layout: { type: String, default: 'total, sizes, prev, pager, next, jumper' },
  background: { type: Boolean, default: true },
  disabled: { type: Boolean, default: false },
  showWhenEmpty: { type: Boolean, default: false }
})

const emit = defineEmits(['update:pageNum', 'update:pageSize', 'change'])
let internalUpdating = false

function handleSizeChange(size) {
  if (size === props.pageSize) return
  internalUpdating = true
  emit('update:pageSize', size)
  emit('update:pageNum', 1)
  emit('change', { pageNum: 1, pageSize: size })
  nextTick(() => {
    internalUpdating = false
  })
}

function handleCurrentChange(page) {
  if (internalUpdating) return
  if (page === props.pageNum) return
  emit('update:pageNum', page)
  emit('change', { pageNum: page, pageSize: props.pageSize })
}
</script>

<style scoped>
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.pagination-wrap :deep(.el-pagination) {
  flex-wrap: wrap;
  justify-content: flex-end;
  row-gap: 8px;
}
</style>
