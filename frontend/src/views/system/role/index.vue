<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" :collapsible="false" @search="handleSearch" @reset="handleReset">
      <el-form-item label="关键字" prop="keyword">
        <el-input v-model="query.keyword" placeholder="角色名称 / 编码" clearable style="width: 200px" />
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
        add-permi="system:role:add"
        @add="openCreate"
        @refresh="fetchList"
      />

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无角色数据">
        <el-table-column v-if="showCol('name')" prop="name" label="角色名称" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="role-name">{{ row.name }}</span>
            <el-tag v-if="isBuiltin(row)" size="small" type="info" effect="plain" class="builtin-tag">内置</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('code')" prop="code" label="角色编码" min-width="132" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('dataScope')" prop="dataScope" label="数据范围" width="142">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="dataScopeTagType(row.dataScope)">
              {{ dataScopeLabel(row.dataScope) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('sortOrder')" prop="sortOrder" label="排序" width="70" align="center" />
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="86" align="center">
          <template #default="{ row }">
            <el-tooltip v-if="canEditRole && isBuiltin(row)" content="内置角色不可修改" placement="top">
              <span>
                <el-switch
                  v-model="row.status"
                  active-value="0"
                  inactive-value="1"
                  inline-prompt
                  active-text="启"
                  inactive-text="停"
                  disabled
                />
              </span>
            </el-tooltip>
            <el-switch
              v-else-if="canEditRole"
              v-model="row.status"
              active-value="0"
              inactive-value="1"
              inline-prompt
              active-text="启"
              inactive-text="停"
              :loading="!!row._statusLoading"
              :before-change="() => handleStatusChange(row)"
            />
            <el-tag v-else :type="row.status === '0' ? 'success' : 'info'" size="small">
              {{ row.status === '0' ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('remark')" prop="remark" label="备注" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.remark) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('createTime')" prop="createTime" label="创建时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="242" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openMenuAssign(row)">菜单权限</el-button>
              <el-button link type="primary" @click="openDataScope(row)">数据范围</el-button>
              <el-tooltip :disabled="!isBuiltin(row)" content="内置角色不可修改" placement="top">
                <span>
                  <el-button
                    v-has-permi="'system:role:edit'"
                    link
                    type="primary"
                    :disabled="isBuiltin(row)"
                    @click="openEdit(row)"
                  >编辑</el-button>
                </span>
              </el-tooltip>
              <el-tooltip :disabled="!isBuiltin(row)" content="内置角色不可删除" placement="top">
                <span>
                  <ConfirmButton
                    v-has-permi="'system:role:delete'"
                    link
                    :disabled="isBuiltin(row)"
                    :message="'确定删除角色「' + row.name + '」吗？已分配给用户的角色无法删除。'"
                    :loading="deletingId === row.id"
                    @confirm="handleDelete(row)"
                  >删除</ConfirmButton>
                </span>
              </el-tooltip>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <Pagination
        v-model:page-num="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        @change="fetchList"
      />
    </div>

    <!-- 新增 / 编辑角色（仅基础信息；数据范围与菜单权限有独立弹窗） -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="560px" :close-on-click-modal="false" append-to-body>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="92px">
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="form.code" placeholder="小写字母开头，如 duty_officer" maxlength="32" />
        </el-form-item>
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入角色名称" maxlength="64" />
        </el-form-item>
        <el-form-item v-if="!isEdit" label="数据范围" prop="dataScope">
          <el-select v-model="form.dataScope" placeholder="请选择数据范围" style="width: 100%">
            <el-option v-for="opt in DATA_SCOPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value">
              <div style="display: flex; justify-content: space-between; gap: 16px">
                <span>{{ opt.label }}</span>
                <span class="text-muted" style="font-size: 12px">{{ opt.desc }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item v-else label="数据范围">
          <span>{{ dataScopeLabel(editTarget && editTarget.dataScope) }}</span>
          <span class="form-tip" style="margin: 0 0 0 8px">如需调整请使用列表中的「数据范围」按钮</span>
        </el-form-item>
        <el-form-item label="排序号" prop="sortOrder">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" controls-position="right" style="width: 180px" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="选填" />
        </el-form-item>
      </el-form>
      <div v-if="!isEdit" class="form-tip" style="margin: -2px 0 0 92px">新角色默认没有菜单权限，创建后请在列表中点击「菜单权限」进行分配。</div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 菜单权限分配树 -->
    <el-dialog
      v-model="menuDialogVisible"
      :title="'菜单权限' + (menuTarget ? ' - ' + menuTarget.name : '')"
      width="660px"
      :close-on-click-modal="false"
      append-to-body
    >
      <div v-loading="menuDialogLoading">
        <el-alert
          v-if="menuReadonly"
          :title="menuTarget && isBuiltin(menuTarget) ? '内置角色仅可查看菜单权限，不允许修改' : '当前账号仅可查看菜单权限'"
          type="info"
          :closable="false"
          show-icon
          style="margin-bottom: 12px"
        />
        <div class="tree-toolbar">
          <el-input v-model="menuKeyword" placeholder="搜索菜单名称 / 权限标识" clearable :prefix-icon="Search" size="small" style="width: 240px" />
          <div>
            <el-button size="small" @click="setMenuExpand(true)">展开全部</el-button>
            <el-button size="small" @click="setMenuExpand(false)">折叠全部</el-button>
          </div>
        </div>
        <div class="tree-box">
          <el-tree
            ref="menuTreeRef"
            :data="menuTree"
            node-key="id"
            show-checkbox
            :props="menuTreeProps"
            :expand-on-click-node="false"
            :filter-node-method="filterMenuNode"
          >
            <template #default="{ data }">
              <span class="menu-tree-node">
                <el-tag size="small" :type="MENU_TYPE_TAG_MAP[data.menuType] || 'info'" effect="plain">
                  {{ MENU_TYPE_LABEL_MAP[data.menuType] || data.menuType }}
                </el-tag>
                <span class="menu-tree-name">{{ data.name }}</span>
                <span v-if="data.perms" class="menu-tree-perms">{{ data.perms }}</span>
              </span>
            </template>
          </el-tree>
        </div>
        <div class="form-tip" style="margin-top: 8px">
          勾选菜单时自动联动下级按钮；父级为半选状态时也会一并保存（与后端 role_menu 关联一致）。
        </div>
      </div>
      <template #footer>
        <el-button @click="menuDialogVisible = false">关闭</el-button>
        <el-button v-if="!menuReadonly" type="primary" :loading="menuSaving" :disabled="menuDialogLoading" @click="submitMenuAssign">保存</el-button>
      </template>
    </el-dialog>

    <!-- 数据范围设置 -->
    <el-dialog
      v-model="scopeDialogVisible"
      :title="'数据范围' + (scopeTarget ? ' - ' + scopeTarget.name : '')"
      width="600px"
      :close-on-click-modal="false"
      append-to-body
    >
      <div v-loading="scopeDialogLoading">
        <el-alert
          v-if="scopeReadonly"
          :title="scopeTarget && isBuiltin(scopeTarget) ? '内置角色仅可查看数据范围，不允许修改' : '当前账号仅可查看数据范围'"
          type="info"
          :closable="false"
          show-icon
          style="margin-bottom: 12px"
        />

        <el-radio-group v-model="scopeForm.dataScope" :disabled="scopeReadonly" class="scope-radio-group">
          <el-radio v-for="opt in DATA_SCOPE_OPTIONS" :key="opt.value" :value="opt.value" class="scope-radio">
            <div class="scope-item">
              <span class="scope-label">{{ opt.label }}</span>
              <span class="scope-desc">{{ opt.desc }}</span>
            </div>
          </el-radio>
        </el-radio-group>

        <div v-if="scopeForm.dataScope === '5'" class="scope-dept-block">
          <div class="scope-dept-title">
            自定义可见部门
            <span class="text-muted">（按勾选的部门精确授权，不自动联动下级）</span>
          </div>
          <el-input
            v-model="scopeDeptKeyword"
            placeholder="搜索部门名称 / 编码"
            clearable
            :prefix-icon="Search"
            size="small"
            style="width: 220px; margin-bottom: 8px"
          />
          <div class="tree-box" style="max-height: 240px">
            <el-tree
              ref="scopeDeptTreeRef"
              :data="deptTree"
              node-key="id"
              show-checkbox
              check-strictly
              default-expand-all
              :props="scopeDeptTreeProps"
              :expand-on-click-node="false"
              :filter-node-method="filterDeptNode"
            />
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="scopeDialogVisible = false">关闭</el-button>
        <el-button v-if="!scopeReadonly" type="primary" :loading="scopeSaving" :disabled="scopeDialogLoading" @click="submitDataScope">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 角色管理：对接 /system/roles 系列接口。
// 重要业务约束（来自后端 SysRoleServiceImpl）：
// 1) 内置角色(builtin=1) 不允许修改和删除，前端对这些角色只提供只读查看，避免无效请求；
// 2) PUT /system/roles/{id} 会先删除全部 role_menu / role_dept 再按请求重建，
//    所以任何一次局部更新（状态、基础信息、菜单、数据范围）都必须带上当前未改动的另一部分 ID，
//    否则会意外清空角色已有的菜单权限或自定义部门；
// 3) 菜单树回显只设置叶子节点，父节点由 el-tree 自动推导为选中/半选，保存时合并半选父节点。
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import { listRoles, createRole, updateRole, deleteRole, getRoleMenuIds, getRoleDeptIds } from '@/api/system/role'
import { getMenuTree } from '@/api/system/menu'
import { getDeptTree } from '@/api/system/dept'
import { useUserStore } from '@/stores/user'
import { hasPermi } from '@/utils/permission'
import { formatDateTime, formatEmpty } from '@/utils/format'
import {
  STATUS_OPTIONS,
  DATA_SCOPE_OPTIONS,
  DATA_SCOPE_LABEL_MAP,
  MENU_TYPE_LABEL_MAP,
  MENU_TYPE_TAG_MAP
} from '@/utils/constants'

const userStore = useUserStore()
const canEditRole = computed(() => hasPermi('system:role:edit', userStore.permissions))

function isBuiltin(role) {
  return !!role && Number(role.builtin) === 1
}

function dataScopeLabel(scope) {
  return DATA_SCOPE_LABEL_MAP[scope] || scope || '-'
}

const SCOPE_TAG_MAP = { '1': 'danger', '2': 'primary', '3': 'warning', '4': 'info', '5': 'warning' }
function dataScopeTagType(scope) {
  return SCOPE_TAG_MAP[scope] || 'info'
}

function trimText(value) {
  return (value || '').trim()
}

// ---------- 列表 ----------
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '' })
const list = ref([])
const total = ref(0)
const loading = ref(false)

const columns = ref([
  { prop: 'name', label: '角色名称' },
  { prop: 'code', label: '角色编码' },
  { prop: 'dataScope', label: '数据范围' },
  { prop: 'sortOrder', label: '排序' },
  { prop: 'status', label: '状态' },
  { prop: 'remark', label: '备注' },
  { prop: 'createTime', label: '创建时间', visible: false }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

async function fetchList() {
  loading.value = true
  try {
    const data = await listRoles({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword,
      status: query.status
    })
    list.value = Array.isArray(data && data.records) ? data.records : []
    total.value = Number((data && data.total) || 0)
  } catch (error) {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchList()
}

function handleReset() {
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  fetchList()
}

// 组装完整 RoleSaveRequest：PUT 为整体覆盖保存，必须带齐全部字段
function buildSavePayload(role, overrides = {}) {
  return {
    code: role.code,
    name: role.name,
    dataScope: role.dataScope || '2',
    sortOrder: role.sortOrder === null || role.sortOrder === undefined ? 0 : role.sortOrder,
    status: role.status || '0',
    remark: role.remark || '',
    menuIds: [],
    deptIds: [],
    ...overrides
  }
}

// ---------- 新增 / 编辑 ----------
const dialogVisible = ref(false)
const dialogMode = ref('create')
const submitting = ref(false)
const formRef = ref(null)
const editTarget = ref(null)

function createInitialForm() {
  return { id: null, code: '', name: '', dataScope: '2', sortOrder: 0, status: '0', remark: '' }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑角色' : '新增角色'))

const formRules = {
  code: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_]{1,31}$/, message: '以小写字母开头，由小写字母、数字、下划线组成，长度 2-32', trigger: 'blur' }
  ],
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  dataScope: [{ required: true, message: '请选择数据范围', trigger: 'change' }],
  sortOrder: [{ required: true, type: 'number', message: '请输入排序号', trigger: 'change' }]
}

function clearValidateSafely(instance) {
  nextTick(() => {
    if (instance) instance.clearValidate()
  })
}

function openCreate() {
  dialogMode.value = 'create'
  editTarget.value = null
  Object.assign(form, createInitialForm())
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
}

function openEdit(row) {
  if (isBuiltin(row)) return
  dialogMode.value = 'edit'
  editTarget.value = row
  Object.assign(form, {
    id: row.id,
    code: row.code || '',
    name: row.name || '',
    dataScope: row.dataScope || '2',
    sortOrder: row.sortOrder === null || row.sortOrder === undefined ? 0 : row.sortOrder,
    status: row.status || '0',
    remark: row.remark || ''
  })
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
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
    if (isEdit.value) {
      const target = editTarget.value
      const [menuIds, deptIds] = await Promise.all([getRoleMenuIds(target.id), getRoleDeptIds(target.id)])
      await updateRole(
        target.id,
        buildSavePayload(target, {
          code: trimText(form.code),
          name: trimText(form.name),
          sortOrder: form.sortOrder,
          status: form.status,
          remark: trimText(form.remark),
          menuIds,
          deptIds: target.dataScope === '5' ? deptIds : []
        })
      )
      ElMessage.success('角色修改成功')
    } else {
      await createRole({
        code: trimText(form.code),
        name: trimText(form.name),
        dataScope: form.dataScope,
        sortOrder: form.sortOrder,
        status: form.status,
        remark: trimText(form.remark),
        menuIds: [],
        deptIds: []
      })
      ElMessage.success('角色创建成功，可继续分配菜单权限与数据范围')
      query.pageNum = 1
    }
    dialogVisible.value = false
    fetchList()
  } catch (error) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

// ---------- 状态开关 ----------
async function handleStatusChange(row) {
  const nextStatus = row.status === '0' ? '1' : '0'
  row._statusLoading = true
  try {
    // 状态变更走整体更新接口：保留原有菜单与自定义部门，避免被清空
    const [menuIds, deptIds] = await Promise.all([getRoleMenuIds(row.id), getRoleDeptIds(row.id)])
    await updateRole(
      row.id,
      buildSavePayload(row, {
        status: nextStatus,
        menuIds,
        deptIds: row.dataScope === '5' ? deptIds : []
      })
    )
    ElMessage.success(nextStatus === '0' ? '角色已启用' : '角色已停用')
    return true
  } catch (error) {
    return false
  } finally {
    row._statusLoading = false
  }
}

// ---------- 删除 ----------
const deletingId = ref(null)

async function handleDelete(row) {
  deletingId.value = row.id
  try {
    await deleteRole(row.id)
    ElMessage.success('角色删除成功')
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
  } catch (error) {
    // 拦截器已提示
  } finally {
    deletingId.value = null
  }
}

// ---------- 菜单权限树 ----------
const menuDialogVisible = ref(false)
const menuDialogLoading = ref(false)
const menuSaving = ref(false)
const menuTree = ref([])
const menuTreeRef = ref(null)
const menuTarget = ref(null)
const menuKeyword = ref('')
const menuReadonly = computed(() => !menuTarget.value || isBuiltin(menuTarget.value) || !canEditRole.value)
const menuTreeProps = computed(() => ({
  label: 'name',
  children: 'children',
  disabled: () => menuReadonly.value
}))

function filterMenuNode(value, data) {
  if (!value) return true
  const keyword = value.trim().toLowerCase()
  return (
    String(data.name || '').toLowerCase().includes(keyword) ||
    String(data.perms || '').toLowerCase().includes(keyword) ||
    String(data.path || '').toLowerCase().includes(keyword)
  )
}

watch(menuKeyword, (value) => {
  if (menuTreeRef.value) menuTreeRef.value.filter(value)
})

function collectIds(nodes, onlyParents, parentSet) {
  const ids = []
  ;(nodes || []).forEach((node) => {
    const hasChildren = Array.isArray(node.children) && node.children.length > 0
    if (!onlyParents || hasChildren) ids.push(node.id)
    if (hasChildren) {
      if (parentSet && onlyParents) parentSet.add(node.id)
      ids.push(...collectIds(node.children, onlyParents, parentSet))
    }
  })
  return ids
}

function setMenuExpand(expand) {
  if (!menuTreeRef.value) return
  collectIds(menuTree.value, true).forEach((id) => {
    const node = menuTreeRef.value.getNode(id)
    if (node && node.childNodes && node.childNodes.length) node.expanded = expand
  })
}

async function openMenuAssign(row) {
  menuTarget.value = row
  menuKeyword.value = ''
  menuTree.value = []
  menuDialogVisible.value = true
  menuDialogLoading.value = true
  try {
    const [tree, ids] = await Promise.all([getMenuTree({}), getRoleMenuIds(row.id)])
    menuTree.value = Array.isArray(tree) ? tree : []
    await nextTick()
    // 只勾选叶子节点：若把父节点 ID 也塞给 setCheckedKeys，el-tree 会把该父节点下未授权的按钮全部勾上
    const parentIds = new Set()
    collectIds(menuTree.value, true, parentIds)
    const checked = Array.isArray(ids) ? ids : []
    const leafIds = checked.filter((id) => !parentIds.has(id))
    if (menuTreeRef.value) {
      menuTreeRef.value.setCheckedKeys([])
      menuTreeRef.value.setCheckedKeys(leafIds)
    }
    // 默认展开一级目录，方便直接看到各业务菜单
    menuTree.value.forEach((node) => {
      if (Array.isArray(node.children) && node.children.length) {
        const treeNode = menuTreeRef.value && menuTreeRef.value.getNode(node.id)
        if (treeNode) treeNode.expanded = true
      }
    })
  } catch (error) {
    menuDialogVisible.value = false
  } finally {
    menuDialogLoading.value = false
  }
}

async function submitMenuAssign() {
  if (menuReadonly.value || menuSaving.value || !menuTreeRef.value || !menuTarget.value) return
  const checkedKeys = menuTreeRef.value.getCheckedKeys() || []
  const halfKeys = menuTreeRef.value.getHalfCheckedKeys() || []
  const menuIds = Array.from(new Set([...halfKeys, ...checkedKeys].map(Number)))
  menuSaving.value = true
  try {
    const target = menuTarget.value
    // 保留该角色原有的自定义部门，防止保存菜单时被清空
    const deptIds = target.dataScope === '5' ? await getRoleDeptIds(target.id) : []
    await updateRole(target.id, buildSavePayload(target, { menuIds, deptIds }))
    ElMessage.success('菜单权限保存成功')
    menuDialogVisible.value = false
  } catch (error) {
    // 拦截器已提示
  } finally {
    menuSaving.value = false
  }
}

// ---------- 数据范围 ----------
const scopeDialogVisible = ref(false)
const scopeDialogLoading = ref(false)
const scopeSaving = ref(false)
const scopeTarget = ref(null)
const deptTree = ref([])
const scopeDeptTreeRef = ref(null)
const scopeDeptKeyword = ref('')
const scopeForm = reactive({ dataScope: '2', deptIds: [] })
const scopeReadonly = computed(() => !scopeTarget.value || isBuiltin(scopeTarget.value) || !canEditRole.value)
const scopeDeptTreeProps = computed(() => ({
  label: 'name',
  children: 'children',
  disabled: () => scopeReadonly.value
}))

function filterDeptNode(value, data) {
  if (!value) return true
  const keyword = value.trim().toLowerCase()
  return String(data.name || '').toLowerCase().includes(keyword) || String(data.code || '').toLowerCase().includes(keyword)
}

watch(scopeDeptKeyword, (value) => {
  if (scopeDeptTreeRef.value) scopeDeptTreeRef.value.filter(value)
})

async function openDataScope(row) {
  scopeTarget.value = row
  scopeForm.dataScope = row.dataScope || '2'
  scopeForm.deptIds = []
  scopeDeptKeyword.value = ''
  scopeDialogVisible.value = true
  scopeDialogLoading.value = true
  try {
    const [tree, deptIds] = await Promise.all([getDeptTree({}), getRoleDeptIds(row.id)])
    deptTree.value = Array.isArray(tree) ? tree : []
    scopeForm.deptIds = Array.isArray(deptIds) ? deptIds.map(Number) : []
    await nextTick()
    if (scopeDeptTreeRef.value) {
      // 部门树使用 check-strictly 精确勾选，回显与保存都是后端返回的原始部门 ID 集合
      scopeDeptTreeRef.value.setCheckedKeys(scopeForm.dataScope === '5' ? scopeForm.deptIds : [])
    }
  } catch (error) {
    scopeDialogVisible.value = false
  } finally {
    scopeDialogLoading.value = false
  }
}

async function submitDataScope() {
  if (scopeReadonly.value || scopeSaving.value || !scopeTarget.value) return
  const deptIds = scopeDeptTreeRef.value ? (scopeDeptTreeRef.value.getCheckedKeys() || []).map(Number) : []
  if (scopeForm.dataScope === '5' && deptIds.length === 0) {
    ElMessage.warning('自定义部门数据范围至少需要勾选一个部门')
    return
  }
  scopeSaving.value = true
  try {
    const target = scopeTarget.value
    // 保留原有菜单权限，仅更新数据范围与自定义部门
    const menuIds = await getRoleMenuIds(target.id)
    await updateRole(
      target.id,
      buildSavePayload(target, {
        dataScope: scopeForm.dataScope,
        menuIds,
        deptIds: scopeForm.dataScope === '5' ? deptIds : []
      })
    )
    ElMessage.success('数据范围保存成功')
    scopeDialogVisible.value = false
    fetchList()
  } catch (error) {
    // 拦截器已提示
  } finally {
    scopeSaving.value = false
  }
}

onMounted(fetchList)
</script>

<style scoped>
.role-name {
  font-weight: 500;
  color: #1f2d3d;
}

.builtin-tag {
  margin-left: 6px;
}

.tree-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
}

.tree-box {
  max-height: 430px;
  padding: 8px;
  overflow: auto;
  border: 1px solid var(--sp-border-color);
  border-radius: 8px;
}

.tree-box :deep(.el-tree-node__content) {
  height: 32px;
  border-radius: 6px;
}

.menu-tree-node {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  font-size: 13.5px;
}

.menu-tree-name {
  color: #2b3a4f;
}

.menu-tree-perms {
  padding: 0 5px;
  font-family: Consolas, Monaco, monospace;
  font-size: 11.5px;
  color: #8a97a8;
  background: #f4f6fa;
  border-radius: 4px;
}

.scope-radio-group {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 4px;
  width: 100%;
}

.scope-radio {
  display: flex;
  align-items: flex-start;
  width: 100%;
  height: auto;
  padding: 8px 10px;
  margin-right: 0;
  border-radius: 8px;
}

.scope-radio:hover {
  background: #f7f9fd;
}

.scope-radio :deep(.el-radio__label) {
  flex: 1;
  min-width: 0;
  padding-left: 10px;
}

.scope-item {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 10px;
}

.scope-label {
  font-size: 13.5px;
  font-weight: 500;
  color: #1f2d3d;
}

.scope-desc {
  font-size: 12px;
  color: #8a97a8;
}

.scope-dept-block {
  padding: 12px;
  margin-top: 12px;
  background: #f8fafd;
  border: 1px solid #e9eef6;
  border-radius: 8px;
}

.scope-dept-title {
  margin-bottom: 8px;
  font-size: 13.5px;
  font-weight: 600;
  color: #334155;
}

.scope-dept-title .text-muted {
  font-weight: 400;
  font-size: 12px;
}
</style>
