<template>
  <div class="table-toolbar">
    <div class="table-toolbar-left">
      <el-button
        v-if="showAdd && allowAdd"
        type="primary"
        :icon="Plus"
        :disabled="addDisabled"
        @click="emit('add')"
      >
        {{ addText }}
      </el-button>
      <el-button
        v-if="showBatchDelete && allowBatchDelete"
        type="danger"
        plain
        :icon="Delete"
        :disabled="batchDeleteDisabled"
        @click="emit('batch-delete')"
      >
        {{ batchDeleteText }}
      </el-button>
      <el-button
        v-if="showExport && allowExport"
        :icon="Download"
        :loading="exporting"
        :disabled="exportDisabled"
        @click="emit('export')"
      >
        {{ exportText }}
      </el-button>
      <!-- 额外按钮（导入、自定义操作等）放在默认插槽，自动排在上述按钮之后 -->
      <slot />
    </div>

    <div class="table-toolbar-right">
      <el-tooltip v-if="showRefresh" content="刷新" placement="top">
        <el-button circle :icon="Refresh" :disabled="refreshing" @click="emit('refresh')" />
      </el-tooltip>

      <el-popover
        v-if="showColumns && columns.length > 0"
        placement="bottom-end"
        :width="200"
        trigger="click"
      >
        <template #reference>
          <span>
            <el-tooltip content="列显隐" placement="top">
              <el-button circle :icon="Setting" />
            </el-tooltip>
          </span>
        </template>
        <div style="display: flex; flex-direction: column; gap: 6px; max-height: 320px; overflow: auto; padding: 2px 4px">
          <div style="margin-bottom: 2px; font-size: 13px; font-weight: 600; color: #334155">列显隐</div>
          <el-checkbox
            v-for="col in columns"
            :key="col.prop"
            :model-value="col.visible !== false"
            :disabled="col.disabled === true"
            style="margin-right: 0"
            @change="(checked) => toggleColumn(col.prop, checked)"
          >
            {{ col.label }}
          </el-checkbox>
        </div>
      </el-popover>
    </div>
  </div>
</template>

<script setup>
/**
 * TableToolbar 表格工具栏
 *
 * 用法（列显隐使用 v-model:columns，页面表格列用 v-if="showCol('username')" 控制）：
 *   const columns = ref([
 *     { prop: 'username', label: '账号' },
 *     { prop: 'phone', label: '手机号' },
 *     { prop: 'loginTime', label: '最后登录', visible: false }   // visible:false 默认隐藏
 *   ])
 *   const showCol = (prop) => columns.value.find(c => c.prop === prop)?.visible !== false
 *
 *   <TableToolbar
 *     v-model:columns="columns"
 *     show-add add-permi="system:user:add"
 *     show-batch-delete batch-delete-permi="system:user:delete" :batch-delete-disabled="!selectedIds.length"
 *     show-export export-permi="system:user:export"
 *     @add="openCreate" @batch-delete="handleBatchDelete" @export="handleExport" @refresh="fetchList"
 *   />
 *
 * 权限：addPermi / batchDeletePermi / exportPermi 不传时按钮仅由 showXxx 控制；
 * 传了权限标识后内部用 hasPermi 判断（兼容超级管理员通配符 *:*:*）。
 * 按钮 props 语义：showXxx 控制功能是否启用，permi 控制当前用户是否可见。
 */
import { computed } from 'vue'
import { Plus, Delete, Download, Refresh, Setting } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { hasPermi } from '@/utils/permission'

defineOptions({ name: 'TableToolbar' })

const props = defineProps({
  /** 列定义：[{ prop, label, visible?: boolean, disabled?: boolean }] */
  columns: { type: Array, default: () => [] },
  showAdd: { type: Boolean, default: false },
  addText: { type: String, default: '新增' },
  addPermi: { type: String, default: '' },
  addDisabled: { type: Boolean, default: false },
  showBatchDelete: { type: Boolean, default: false },
  batchDeleteText: { type: String, default: '批量删除' },
  batchDeletePermi: { type: String, default: '' },
  batchDeleteDisabled: { type: Boolean, default: false },
  showExport: { type: Boolean, default: false },
  exportText: { type: String, default: '导出' },
  exportPermi: { type: String, default: '' },
  exportDisabled: { type: Boolean, default: false },
  exporting: { type: Boolean, default: false },
  showRefresh: { type: Boolean, default: true },
  refreshing: { type: Boolean, default: false },
  showColumns: { type: Boolean, default: true }
})

const emit = defineEmits(['add', 'batch-delete', 'export', 'refresh', 'update:columns'])
const userStore = useUserStore()

const allowAdd = computed(() => hasPermi(props.addPermi, userStore.permissions))
const allowBatchDelete = computed(() => hasPermi(props.batchDeletePermi, userStore.permissions))
const allowExport = computed(() => hasPermi(props.exportPermi, userStore.permissions))

function toggleColumn(prop, checked) {
  const next = props.columns.map((col) => ({
    ...col,
    visible: col.prop === prop ? checked : col.visible !== false
  }))
  emit('update:columns', next)
}
</script>

<style scoped>
.table-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.table-toolbar-left,
.table-toolbar-right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.table-toolbar-left :deep(.el-button + .el-button),
.table-toolbar-right :deep(.el-button + .el-button) {
  margin-left: 0;
}
</style>
