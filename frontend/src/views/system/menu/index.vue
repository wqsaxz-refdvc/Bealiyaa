<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" :collapsible="false" @search="handleSearch" @reset="handleReset">
      <el-form-item label="菜单名称" prop="name">
        <el-input v-model="query.name" placeholder="菜单名称" clearable style="width: 200px" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="opt in STATUS_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
    </SearchForm>

    <div class="table-card">
      <TableToolbar
        v-model:columns="columns"
        show-add
        add-permi="system:menu:add"
        @add="openCreate(null)"
        @refresh="refreshAll"
      >
        <el-button :icon="Expand" @click="toggleAll(true)">展开全部</el-button>
        <el-button :icon="Fold" @click="toggleAll(false)">折叠全部</el-button>
      </TableToolbar>

      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="treeData"
        row-key="id"
        :tree-props="{ children: 'children' }"
        border
        empty-text="暂无菜单数据"
      >
        <el-table-column v-if="showCol('name')" prop="name" label="菜单名称" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="menu-name-cell">
              <el-icon v-if="row.icon" class="menu-row-icon"><component :is="resolveIcon(row.icon)" /></el-icon>
              <span>{{ row.name }}</span>
            </span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('menuType')" prop="menuType" label="类型" width="72" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="MENU_TYPE_TAG_MAP[row.menuType] || 'info'">
              {{ MENU_TYPE_LABEL_MAP[row.menuType] || row.menuType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('icon')" prop="icon" label="图标" width="126" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.icon" class="icon-text">
              <el-icon><component :is="resolveIcon(row.icon)" /></el-icon>
              <span>{{ row.icon }}</span>
            </span>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('path')" prop="path" label="路由地址" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.path" class="code-text">{{ row.path }}</span>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('component')" prop="component" label="组件路径" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.component" class="code-text">{{ row.component }}</span>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('perms')" prop="perms" label="权限标识" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.perms" class="code-text">{{ row.perms }}</span>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('sortOrder')" prop="sortOrder" label="排序" width="64" align="center" />
        <el-table-column v-if="showCol('visible')" prop="visible" label="显示" width="74" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.menuType !== 'F'" size="small" effect="plain" :type="row.visible === '0' ? 'success' : 'info'">
              {{ row.visible === '0' ? '显示' : '隐藏' }}
            </el-tag>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="74" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="row.status === '0' ? 'success' : 'info'">
              {{ row.status === '0' ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="212" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button
                v-if="row.menuType !== 'F'"
                v-has-permi="'system:menu:add'"
                link
                type="primary"
                @click="openCreate(row)"
              >新增下级</el-button>
              <el-button v-has-permi="'system:menu:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <ConfirmButton
                v-has-permi="'system:menu:delete'"
                :message="'确定删除菜单「' + row.name + '」吗？存在子菜单时无法删除。'"
                :loading="deletingId === row.id"
                @confirm="handleDelete(row)"
              >删除</ConfirmButton>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="700px" :close-on-click-modal="false" append-to-body>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="92px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="上级菜单" prop="parentId">
              <el-select v-model="form.parentId" filterable placeholder="请选择上级菜单" style="width: 100%">
                <el-option v-for="opt in parentOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单类型" prop="menuType">
              <el-radio-group v-model="form.menuType">
                <el-radio-button v-for="opt in MENU_TYPE_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio-button>
              </el-radio-group>
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="菜单名称" prop="name">
              <el-input v-model="form.name" placeholder="如 用户管理" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序号" prop="sortOrder">
              <el-input-number v-model="form.sortOrder" :min="0" :max="9999" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>

          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item label="菜单图标" prop="icon">
              <div style="display: flex; align-items: center; gap: 8px; width: 100%">
                <el-select v-model="form.icon" filterable clearable placeholder="选择图标" style="flex: 1; min-width: 0">
                  <el-option v-for="name in ICON_NAMES" :key="name" :label="name" :value="name">
                    <span class="icon-option">
                      <el-icon><component :is="resolveIcon(name)" /></el-icon>
                      <span>{{ name }}</span>
                    </span>
                  </el-option>
                </el-select>
                <span v-if="form.icon" class="icon-preview" :title="form.icon">
                  <el-icon :size="18"><component :is="resolveIcon(form.icon)" /></el-icon>
                </span>
              </div>
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item label="显示状态" prop="visible">
              <el-radio-group v-model="form.visible">
                <el-radio value="0">显示</el-radio>
                <el-radio value="1">隐藏</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>

          <el-col v-if="form.menuType !== 'F'" :span="12">
            <el-form-item label="路由地址" prop="path">
              <el-input v-model="form.path" placeholder="以 / 开头，如 /system/user" maxlength="128" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.menuType === 'C'" :span="12">
            <el-form-item label="组件路径" prop="component">
              <el-input v-model="form.component" placeholder="如 system/user/index" maxlength="128" />
              <div class="form-tip">对应 src/views/ 下的路径（不带 .vue）；文件不存在时自动回退到「功能建设中」占位页。</div>
            </el-form-item>
          </el-col>

          <el-col v-if="form.menuType !== 'M'" :span="12">
            <el-form-item label="权限标识" prop="perms">
              <el-input v-model="form.perms" placeholder="如 system:user:add" maxlength="100" />
              <div class="form-tip">{{ form.menuType === 'F' ? '按钮类型必填，格式如 system:user:add' : '菜单可填写列表权限，如 alarm:list' }}</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>

          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 菜单管理：对接 /system/menus 系列接口（tree / create / update / delete）。
// 说明：
// 1) 后端菜单类型 M=目录、C=菜单、F=按钮；C 必须填 path+component，M 必须填 path，F 必须填 perms；
// 2) 上级菜单选项来自完整菜单树 allMenus（不能用当前筛选后的 treeData），并在编辑时排除自身及后代；
// 3) 编辑时把不适用字段传空串而不是 null：MyBatis-Plus updateById 默认忽略 null，空串才能真正清掉旧值；
// 4) 保存后同时刷新列表树与完整菜单树，保证上级菜单选项最新。
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Expand, Fold } from '@element-plus/icons-vue'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import { getMenuTree, createMenu, updateMenu, deleteMenu } from '@/api/system/menu'
import { resolveIcon, ICON_NAMES } from '@/utils/icons'
import { STATUS_OPTIONS, MENU_TYPE_OPTIONS, MENU_TYPE_LABEL_MAP, MENU_TYPE_TAG_MAP } from '@/utils/constants'

function trimText(value) {
  return (value || '').trim()
}

// ---------- 列表 ----------
const query = reactive({ name: '', status: '' })
const treeData = ref([])
const allMenus = ref([])
const loading = ref(false)
const tableRef = ref(null)

const columns = ref([
  { prop: 'name', label: '菜单名称' },
  { prop: 'menuType', label: '类型' },
  { prop: 'icon', label: '图标', visible: false },
  { prop: 'path', label: '路由地址' },
  { prop: 'component', label: '组件路径', visible: false },
  { prop: 'perms', label: '权限标识' },
  { prop: 'sortOrder', label: '排序' },
  { prop: 'visible', label: '显示' },
  { prop: 'status', label: '状态' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

function toggleAll(expand) {
  if (!tableRef.value) return
  const walk = (nodes) => {
    ;(nodes || []).forEach((node) => {
      if (Array.isArray(node.children) && node.children.length) {
        tableRef.value.toggleRowExpansion(node, expand)
        walk(node.children)
      }
    })
  }
  walk(treeData.value)
}

async function fetchTree() {
  loading.value = true
  try {
    const data = await getMenuTree({ name: query.name, status: query.status })
    treeData.value = Array.isArray(data) ? data : []
    await nextTick()
    if (!tableRef.value) return
    // 有筛选条件时展开全部祖先，否则只展开一级目录，避免 90+ 个按钮一次性铺满屏幕
    const expandAll = !!(trimText(query.name) || query.status)
    const walk = (nodes) => {
      ;(nodes || []).forEach((node) => {
        if (Array.isArray(node.children) && node.children.length) {
          if (expandAll) tableRef.value.toggleRowExpansion(node, true)
          walk(node.children)
        }
      })
    }
    if (expandAll) walk(treeData.value)
    else {
      treeData.value.forEach((node) => {
        if (Array.isArray(node.children) && node.children.length) tableRef.value.toggleRowExpansion(node, true)
      })
    }
  } catch (error) {
    treeData.value = []
  } finally {
    loading.value = false
  }
}

async function loadAllMenus() {
  try {
    const data = await getMenuTree({})
    allMenus.value = Array.isArray(data) ? data : []
  } catch (error) {
    allMenus.value = []
  }
}

async function refreshAll() {
  await Promise.all([loadAllMenus(), fetchTree()])
}

function handleSearch() {
  fetchTree()
}

function handleReset() {
  query.name = ''
  query.status = ''
  fetchTree()
}

// ---------- 上级菜单选项 ----------
function findNode(nodes, id) {
  for (const node of nodes || []) {
    if (node.id === id) return node
    const found = findNode(node.children, id)
    if (found) return found
  }
  return null
}

function collectSubtreeIds(node, set) {
  if (!node) return
  set.add(node.id)
  ;(node.children || []).forEach((child) => collectSubtreeIds(child, set))
}

const parentOptions = computed(() => {
  const exclude = new Set()
  if (isEdit.value && editingRow.value) {
    const target = findNode(allMenus.value, editingRow.value.id) || editingRow.value
    collectSubtreeIds(target, exclude)
  }
  const out = [{ value: 0, label: '主目录' }]
  const walk = (nodes, depth) => {
    ;(nodes || []).forEach((node) => {
      if (node.menuType === 'F' || exclude.has(node.id)) return
      const indent = depth > 0 ? '\u00A0\u00A0'.repeat(depth) + '└ ' : ''
      out.push({ value: node.id, label: indent + node.name })
      if (Array.isArray(node.children) && node.children.length) walk(node.children, depth + 1)
    })
  }
  walk(allMenus.value, 0)
  return out
})

// ---------- 新增 / 编辑 ----------
const dialogVisible = ref(false)
const dialogMode = ref('create')
const submitting = ref(false)
const formRef = ref(null)
const editingRow = ref(null)

function createInitialForm() {
  return {
    id: null,
    parentId: 0,
    name: '',
    sortOrder: 0,
    menuType: 'M',
    path: '',
    component: '',
    visible: '0',
    icon: '',
    perms: '',
    status: '0',
    remark: ''
  }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑菜单' : '新增菜单'))

function validatePath(rule, value, callback) {
  if (form.menuType === 'M' && !trimText(value)) callback(new Error('目录类型必须填写路由地址'))
  else if (form.menuType === 'C' && !trimText(value)) callback(new Error('菜单类型必须填写路由地址'))
  else callback()
}

function validateComponent(rule, value, callback) {
  if (form.menuType === 'C' && !trimText(value)) callback(new Error('菜单类型必须填写组件路径'))
  else callback()
}

function validatePerms(rule, value, callback) {
  if (form.menuType === 'F' && !trimText(value)) callback(new Error('按钮类型必须填写权限标识'))
  else callback()
}

const formRules = {
  parentId: [
    {
      validator: (rule, value, callback) => {
        if (value === null || value === undefined || value === '') callback(new Error('请选择上级菜单'))
        else callback()
      },
      trigger: 'change'
    }
  ],
  menuType: [{ required: true, message: '请选择菜单类型', trigger: 'change' }],
  name: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
  sortOrder: [{ required: true, type: 'number', message: '请输入排序号', trigger: 'change' }],
  path: [{ validator: validatePath, trigger: 'blur' }],
  component: [{ validator: validateComponent, trigger: 'blur' }],
  perms: [{ validator: validatePerms, trigger: 'blur' }]
}

watch(
  () => form.menuType,
  () => {
    nextTick(() => {
      if (formRef.value) formRef.value.clearValidate(['path', 'component', 'perms'])
    })
  }
)

function clearValidateSafely() {
  nextTick(() => {
    if (formRef.value) formRef.value.clearValidate()
  })
}

async function openCreate(parentRow) {
  dialogMode.value = 'create'
  editingRow.value = null
  const defaultType = parentRow ? (parentRow.menuType === 'M' ? 'C' : 'F') : 'M'
  Object.assign(form, createInitialForm(), {
    parentId: parentRow ? parentRow.id : 0,
    menuType: defaultType
  })
  dialogVisible.value = true
  clearValidateSafely()
  if (allMenus.value.length === 0) await loadAllMenus()
}

async function openEdit(row) {
  dialogMode.value = 'edit'
  editingRow.value = row
  Object.assign(form, createInitialForm(), {
    id: row.id,
    parentId: row.parentId === null || row.parentId === undefined ? 0 : row.parentId,
    name: row.name || '',
    sortOrder: row.sortOrder === null || row.sortOrder === undefined ? 0 : row.sortOrder,
    menuType: row.menuType || 'C',
    path: row.path || '',
    component: row.component || '',
    visible: row.visible || '0',
    icon: row.icon || '',
    perms: row.perms || '',
    status: row.status || '0',
    remark: row.remark || ''
  })
  dialogVisible.value = true
  clearValidateSafely()
  if (allMenus.value.length === 0) await loadAllMenus()
}

function buildMenuPayload() {
  const type = form.menuType
  return {
    parentId: form.parentId === null || form.parentId === undefined ? 0 : form.parentId,
    name: trimText(form.name),
    sortOrder: form.sortOrder === null || form.sortOrder === undefined ? 0 : form.sortOrder,
    menuType: type,
    // 不适用字段传空串以覆盖旧值（null 会被 MyBatis-Plus updateById 忽略）
    path: type === 'F' ? '' : trimText(form.path),
    component: type === 'C' ? trimText(form.component) : '',
    visible: type === 'F' ? '0' : (form.visible || '0'),
    icon: type === 'F' ? '' : trimText(form.icon),
    perms: type === 'M' ? '' : trimText(form.perms),
    status: form.status || '0',
    remark: trimText(form.remark)
  }
}

async function submitForm() {
  if (!formRef.value || submitting.value) return
  try {
    await formRef.value.validate()
  } catch (error) {
    return
  }
  submitting.value = true
  try {
    const payload = buildMenuPayload()
    if (isEdit.value) {
      await updateMenu(form.id, payload)
      ElMessage.success('菜单修改成功')
    } else {
      await createMenu(payload)
      ElMessage.success('菜单新增成功')
    }
    dialogVisible.value = false
    await refreshAll()
  } catch (error) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

// ---------- 删除 ----------
const deletingId = ref(null)

async function handleDelete(row) {
  deletingId.value = row.id
  try {
    await deleteMenu(row.id)
    ElMessage.success('菜单删除成功')
    await refreshAll()
  } catch (error) {
    // 拦截器已提示
  } finally {
    deletingId.value = null
  }
}

onMounted(() => {
  refreshAll()
})
</script>

<style scoped>
.menu-name-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.menu-row-icon {
  font-size: 15px;
  color: #5c6b7f;
}
</style>
