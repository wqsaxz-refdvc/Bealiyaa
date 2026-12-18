<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" :collapsible="false" @search="handleSearch" @reset="handleReset">
      <el-form-item label="部门名称" prop="name">
        <el-input v-model="query.name" placeholder="部门名称" clearable style="width: 200px" />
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
        add-permi="system:dept:add"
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
        default-expand-all
        border
        empty-text="暂无部门数据"
      >
        <el-table-column v-if="showCol('name')" prop="name" label="部门名称" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="dept-name-cell">
              <el-icon class="dept-row-icon"><OfficeBuilding /></el-icon>
              <span>{{ row.name }}</span>
              <el-tag v-if="isRoot(row)" size="small" type="warning" effect="plain">根</el-tag>
            </span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('code')" prop="code" label="部门编码" min-width="112" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('leader')" prop="leader" label="负责人" width="92" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.leader) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('phone')" prop="phone" label="联系电话" width="132" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.phone) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('sortOrder')" prop="sortOrder" label="排序" width="64" align="center" />
        <el-table-column v-if="showCol('shareable')" prop="shareable" label="数据共享" width="98" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="Number(row.shareable) === 1 ? 'success' : 'info'">
              {{ Number(row.shareable) === 1 ? '参与共享' : '不共享' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="76" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="row.status === '0' ? 'success' : 'info'">
              {{ row.status === '0' ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('remark')" prop="remark" label="备注" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.remark) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('createTime')" prop="createTime" label="创建时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="212" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button v-has-permi="'system:dept:add'" link type="primary" @click="openCreate(row)">新增下级</el-button>
              <el-tooltip :disabled="!isRoot(row)" content="根部门无有效上级部门，后端不允许编辑或删除" placement="top">
                <span>
                  <el-button
                    v-has-permi="'system:dept:edit'"
                    link
                    type="primary"
                    :disabled="isRoot(row)"
                    @click="openEdit(row)"
                  >编辑</el-button>
                </span>
              </el-tooltip>
              <el-tooltip :disabled="!isRoot(row)" content="根部门无有效上级部门，后端不允许编辑或删除" placement="top">
                <span>
                  <ConfirmButton
                    v-has-permi="'system:dept:delete'"
                    link
                    :disabled="isRoot(row)"
                    :message="'确定删除部门「' + row.name + '」吗？存在下级部门或用户时无法删除。'"
                    :loading="deletingId === row.id"
                    @confirm="handleDelete(row)"
                  >删除</ConfirmButton>
                </span>
              </el-tooltip>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="660px" :close-on-click-modal="false" append-to-body>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="108px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="上级部门" prop="parentId">
              <el-tree-select
                v-model="form.parentId"
                :data="parentTree"
                node-key="id"
                :props="{ label: 'name', children: 'children' }"
                check-strictly
                default-expand-all
                :render-after-expand="false"
                placeholder="请选择上级部门"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="部门编码" prop="code">
              <el-input v-model="form.code" placeholder="如 PCS_CD" maxlength="32" />
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="部门名称" prop="name">
              <el-input v-model="form.name" placeholder="如 城东派出所" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序号" prop="sortOrder">
              <el-input-number v-model="form.sortOrder" :min="0" :max="9999" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="负责人" prop="leader">
              <el-input v-model="form.leader" placeholder="选填" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model="form.phone" placeholder="选填，如 024-22330001" maxlength="20" />
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="部门状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="参与数据共享" prop="shareable">
              <el-radio-group v-model="form.shareable">
                <el-radio :value="1">是</el-radio>
                <el-radio :value="0">否</el-radio>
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
      <div class="form-tip" style="margin: -4px 0 0 108px">
        是否参与数据共享决定该部门能否作为数据共享的接收方；根部门不支持编辑或删除。
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 部门管理：对接 /system/depts 系列接口（tree / create / update / delete）。
// 说明：
// 1) 后端 SysDeptServiceImpl.update 要求 parentId 必须是已存在的部门（requireParent），
//    根部门(parentId=0, id=1) 无法通过校验，因此前端对根部门禁用编辑/删除，仅保留「新增下级」；
// 2) 上级部门选项来自完整部门树 allDepts（不受当前筛选影响），编辑非根部门时排除自身及其子树；
// 3) shareable 为 Integer：1 参与跨部门数据共享，0 不参与；status 仍按 '0' 正常 / '1' 停用。
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Expand, Fold, OfficeBuilding } from '@element-plus/icons-vue'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import { getDeptTree, createDept, updateDept, deleteDept } from '@/api/system/dept'
import { formatDateTime, formatEmpty } from '@/utils/format'
import { STATUS_OPTIONS } from '@/utils/constants'

function trimText(value) {
  return (value || '').trim()
}

function isRoot(row) {
  return !!row && (row.parentId === 0 || row.id === 1)
}

// ---------- 列表 ----------
const query = reactive({ name: '', status: '' })
const treeData = ref([])
const allDepts = ref([])
const loading = ref(false)
const tableRef = ref(null)

const columns = ref([
  { prop: 'name', label: '部门名称' },
  { prop: 'code', label: '部门编码' },
  { prop: 'leader', label: '负责人' },
  { prop: 'phone', label: '联系电话' },
  { prop: 'sortOrder', label: '排序' },
  { prop: 'shareable', label: '数据共享' },
  { prop: 'status', label: '状态' },
  { prop: 'remark', label: '备注', visible: false },
  { prop: 'createTime', label: '创建时间', visible: false }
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
    const data = await getDeptTree({ name: query.name, status: query.status })
    treeData.value = Array.isArray(data) ? data : []
    await nextTick()
    if (!tableRef.value) return
    // 统一展开全部可见节点，方便直观看到组织架构
    const walk = (nodes) => {
      ;(nodes || []).forEach((node) => {
        if (Array.isArray(node.children) && node.children.length) {
          tableRef.value.toggleRowExpansion(node, true)
          walk(node.children)
        }
      })
    }
    walk(treeData.value)
  } catch (error) {
    treeData.value = []
  } finally {
    loading.value = false
  }
}

async function loadAllDepts() {
  try {
    const data = await getDeptTree({})
    allDepts.value = Array.isArray(data) ? data : []
  } catch (error) {
    allDepts.value = []
  }
}

async function refreshAll() {
  await Promise.all([loadAllDepts(), fetchTree()])
}

function handleSearch() {
  fetchTree()
}

function handleReset() {
  query.name = ''
  query.status = ''
  fetchTree()
}

// ---------- 上级部门选项 ----------
function removeSubtree(nodes, id) {
  return (nodes || [])
    .filter((node) => node.id !== id)
    .map((node) => ({
      ...node,
      children: node.children && node.children.length ? removeSubtree(node.children, id) : node.children
    }))
}

const parentTree = computed(() => {
  if (!isEdit.value || !form.id) return allDepts.value
  // 移除自身后，其所有后代也随子树一起被移除，避免把上级部门选成自己或下级
  return removeSubtree(allDepts.value, form.id)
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
    parentId: null,
    code: '',
    name: '',
    leader: '',
    phone: '',
    sortOrder: 0,
    status: '0',
    shareable: 1,
    remark: ''
  }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑部门' : '新增部门'))

const formRules = {
  parentId: [
    {
      validator: (rule, value, callback) => {
        if (value === null || value === undefined || value === '') callback(new Error('请选择上级部门'))
        else callback()
      },
      trigger: 'change'
    }
  ],
  code: [{ required: true, message: '请输入部门编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入部门名称', trigger: 'blur' }],
  sortOrder: [{ required: true, type: 'number', message: '请输入排序号', trigger: 'change' }]
}

function clearValidateSafely() {
  nextTick(() => {
    if (formRef.value) formRef.value.clearValidate()
  })
}

async function ensureAllDepts() {
  if (allDepts.value.length === 0) await loadAllDepts()
}

function findRootDept() {
  return allDepts.value.find((node) => node.parentId === 0) || allDepts.value[0] || null
}

async function openCreate(parentRow) {
  dialogMode.value = 'create'
  editingRow.value = null
  Object.assign(form, createInitialForm(), {
    parentId: parentRow ? parentRow.id : null
  })
  dialogVisible.value = true
  clearValidateSafely()
  await ensureAllDepts()
  if (!form.parentId) {
    const root = findRootDept()
    if (root) form.parentId = root.id
  }
}

async function openEdit(row) {
  if (isRoot(row)) return
  dialogMode.value = 'edit'
  editingRow.value = row
  Object.assign(form, createInitialForm(), {
    id: row.id,
    parentId: row.parentId,
    code: row.code || '',
    name: row.name || '',
    leader: row.leader || '',
    phone: row.phone || '',
    sortOrder: row.sortOrder === null || row.sortOrder === undefined ? 0 : row.sortOrder,
    status: row.status || '0',
    shareable: Number(row.shareable) === 0 ? 0 : 1,
    remark: row.remark || ''
  })
  dialogVisible.value = true
  clearValidateSafely()
  await ensureAllDepts()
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
    const payload = {
      parentId: form.parentId,
      code: trimText(form.code),
      name: trimText(form.name),
      leader: trimText(form.leader),
      phone: trimText(form.phone),
      sortOrder: form.sortOrder === null || form.sortOrder === undefined ? 0 : form.sortOrder,
      status: form.status || '0',
      shareable: Number(form.shareable) === 0 ? 0 : 1,
      remark: trimText(form.remark)
    }
    if (isEdit.value) {
      await updateDept(form.id, payload)
      ElMessage.success('部门修改成功')
    } else {
      await createDept(payload)
      ElMessage.success('部门新增成功')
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
    await deleteDept(row.id)
    ElMessage.success('部门删除成功')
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
.dept-name-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.dept-row-icon {
  font-size: 15px;
  color: #5c6b7f;
}
</style>
