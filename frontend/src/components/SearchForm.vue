<template>
  <div class="search-card">
    <el-form
      ref="formRef"
      :model="model"
      inline
      class="search-form"
      @submit.prevent="handleSearch"
    >
      <slot :collapsed="isCollapsed" />

      <el-form-item class="search-actions">
        <el-button type="primary" native-type="submit" :icon="Search" :loading="loading">查询</el-button>
        <el-button :icon="RefreshLeft" :disabled="loading" @click="handleReset">重置</el-button>
        <el-button v-if="collapsible" link type="primary" @click="toggle">
          {{ isCollapsed ? '展开' : '收起' }}
          <el-icon class="el-icon--right">
            <component :is="isCollapsed ? ArrowDown : ArrowUp" />
          </el-icon>
        </el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
/**
 * SearchForm 可折叠查询表单
 *
 * 用法：
 *   <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
 *     <template #default="{ collapsed }">
 *       <el-form-item label="账号" prop="username">
 *         <el-input v-model="query.username" placeholder="请输入账号" clearable style="width: 180px" />
 *       </el-form-item>
 *       <el-form-item v-if="!collapsed" label="状态" prop="status">
 *         <el-select v-model="query.status" clearable placeholder="全部" style="width: 140px">...</el-select>
 *       </el-form-item>
 *     </template>
 *   </SearchForm>
 *
 * 约定：
 * - 高频字段直接放在默认插槽；低频字段用 v-if="!collapsed" 控制；
 * - 点击查询 / 在输入框回车触发 search；点击重置仅触发 reset（由页面把字段复位、pageNum=1 后重新查询）；
 * - collapsible=false 时隐藏展开/收起按钮，始终展示全部字段。
 */
import { ref } from 'vue'
import { Search, RefreshLeft, ArrowDown, ArrowUp } from '@element-plus/icons-vue'

defineOptions({ name: 'SearchForm' })

const props = defineProps({
  /** 查询条件对象（仅用于 el-form 上下文，重置逻辑由父组件负责） */
  model: { type: Object, default: () => ({}) },
  collapsible: { type: Boolean, default: true },
  defaultCollapsed: { type: Boolean, default: true },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['search', 'reset'])
const formRef = ref(null)
const isCollapsed = ref(props.collapsible ? props.defaultCollapsed : false)

function toggle() {
  isCollapsed.value = !isCollapsed.value
}

function handleSearch() {
  emit('search')
}

function handleReset() {
  emit('reset')
}
</script>

<style scoped>
.search-card {
  padding: 14px 16px 2px;
  background: #fff;
  border-radius: var(--sp-card-radius);
  box-shadow: 0 1px 4px rgba(15, 31, 53, 0.06);
}

.search-form {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
}

.search-form :deep(.el-form-item) {
  margin-right: 16px;
  margin-bottom: 12px;
}

.search-form :deep(.el-form-item__label) {
  padding-right: 8px;
  color: var(--sp-text-secondary);
}

.search-actions {
  margin-left: auto !important;
  margin-right: 0 !important;
}

.search-actions :deep(.el-button + .el-button) {
  margin-left: 8px;
}
</style>
