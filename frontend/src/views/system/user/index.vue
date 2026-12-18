<template>
  <div class="user-layout">
    <!-- 左侧部门树：点击节点按部门筛选，支持关键字过滤 -->
    <aside v-if="deptTreeAvailable" class="dept-panel page-card">
      <div class="dept-panel-head">
        <span class="dept-panel-title">组织部门</span>
        <el-tooltip content="刷新部门" placement="top">
          <el-button link type="primary" :icon="Refresh" :loading="deptLoading" @click="loadDepts" />
        </el-tooltip>
      </div>
      <el-input
        v-model="deptKeyword"
        placeholder="搜索部门名称 / 编码"
        clearable
        :prefix-icon="Search"
        size="default"
      />
      <div class="dept-all" :class="{ active: query.deptId === null }" @click="handleDeptClear">
        <el-icon><OfficeBuilding /></el-icon>
        <span>全部部门</span>
      </div>
      <el-scrollbar class="dept-tree-wrap">
        <el-tree
          ref="deptTreeRef"
          :data="deptTree"
          node-key="id"
          :props="{ label: 'name', children: 'children' }"
          default-expand-all
          highlight-current
          :expand-on-click-node="false"
          :filter-node-method="filterDeptNode"
          @node-click="handleDeptClick"
        >
          <template #default="{ data }">
            <span class="dept-node">
              <span class="dept-node-name">{{ data.name }}</span>
              <el-tag v-if="data.shareable === 0" size="small" type="info" effect="plain">不共享</el-tag>
            </span>
          </template>
        </el-tree>
      </el-scrollbar>
    </aside>

    <div class="user-main">
      <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
        <template #default="{ collapsed }">
          <el-form-item label="账号" prop="username">
            <el-input v-model="query.username" placeholder="登录账号" clearable style="width: 140px" />
          </el-form-item>
          <el-form-item label="姓名" prop="nickName">
            <el-input v-model="query.nickName" placeholder="姓名" clearable style="width: 120px" />
          </el-form-item>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="query.phone" placeholder="手机号" clearable style="width: 140px" />
          </el-form-item>
          <el-form-item v-if="!collapsed" label="状态" prop="status">
            <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="opt in STATUS_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </template>
      </SearchForm>

      <div class="table-card">
        <TableToolbar
          v-model:columns="columns"
          show-add
          add-permi="system:user:add"
          @add="openCreate"
          @refresh="fetchList"
        />

        <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无用户数据">
          <el-table-column v-if="showCol('username')" prop="username" label="登录账号" width="118" show-overflow-tooltip />
          <el-table-column v-if="showCol('nickName')" prop="nickName" label="姓名" width="96" show-overflow-tooltip />
          <el-table-column v-if="showCol('policeNo')" prop="policeNo" label="警号" width="88" show-overflow-tooltip />
          <el-table-column v-if="showCol('phone')" prop="phone" label="手机号" width="126" show-overflow-tooltip />
          <el-table-column v-if="showCol('email')" prop="email" label="邮箱" min-width="170" show-overflow-tooltip />
          <el-table-column v-if="showCol('deptName')" prop="deptName" label="所属部门" min-width="128" show-overflow-tooltip />
          <el-table-column v-if="showCol('status')" prop="status" label="状态" width="84" align="center">
            <template #default="{ row }">
              <el-switch
                v-if="canEditUser"
                v-model="row.status"
                active-value="0"
                inactive-value="1"
                inline-prompt
                active-text="启"
                inactive-text="停"
                :disabled="isSuperAdminRow(row)"
                :loading="!!row._statusLoading"
                :before-change="() => handleStatusChange(row)"
              />
              <el-tag v-else :type="row.status === '0' ? 'success' : 'info'" size="small">
                {{ row.status === '0' ? '正常' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="showCol('loginTime')" prop="loginTime" label="最后登录" width="164">
            <template #default="{ row }">{{ formatDateTime(row.loginTime) }}</template>
          </el-table-column>
          <el-table-column v-if="showCol('createTime')" prop="createTime" label="创建时间" width="164">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="208" fixed="right" align="center">
            <template #default="{ row }">
              <div class="table-actions">
                <el-button v-has-permi="'system:user:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
                <el-tooltip :disabled="!isSuperAdminRow(row)" content="超级管理员角色不可变更" placement="top">
                  <span>
                    <el-button
                      v-has-permi="'system:user:edit'"
                      link
                      type="primary"
                      :disabled="isSuperAdminRow(row)"
                      @click="openRoleAssign(row)"
                    >角色</el-button>
                  </span>
                </el-tooltip>
                <el-button v-has-permi="'system:user:resetPwd'" link type="primary" @click="openResetPassword(row)">重置密码</el-button>
                <ConfirmButton
                  v-if="!isSuperAdminRow(row)"
                  v-has-permi="'system:user:delete'"
                  :message="'确定删除用户「' + row.nickName + '」吗？删除后不可恢复。'"
                  :loading="deletingId === row.id"
                  @confirm="handleDelete(row)"
                >删除</ConfirmButton>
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
    </div>

    <!-- 新增 / 编辑用户 -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="720px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="formRules" label-width="92px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="所属部门" prop="deptId">
              <el-tree-select
                v-model="form.deptId"
                :data="deptTree"
                node-key="id"
                :props="{ label: 'name', children: 'children' }"
                check-strictly
                default-expand-all
                :render-after-expand="false"
                placeholder="请选择所属部门"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="登录账号" prop="username">
              <el-input v-model="form.username" :disabled="isEdit" placeholder="字母开头，3-32 位" maxlength="32" />
            </el-form-item>
          </el-col>

          <el-col v-if="!isEdit" :span="12">
            <el-form-item label="初始密码" prop="password">
              <el-input v-model="form.password" type="password" show-password placeholder="6-32 位" autocomplete="new-password" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="姓名" prop="nickName">
              <el-input v-model="form.nickName" placeholder="请输入姓名" maxlength="64" />
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="警号" prop="policeNo">
              <el-input v-model="form.policeNo" placeholder="请输入警号" maxlength="32" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" placeholder="11 位手机号" maxlength="11" />
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="选填" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="性别" prop="sex">
              <!-- GENDER 字典项 code 为 MALE/FEMALE/UNKNOWN，value 才是 0/1/2，与 sys_user.sex 对齐 -->
              <DictSelect v-model="form.sex" type="GENDER" value-field="value" :clearable="false" style="width: 100%" />
            </el-form-item>
          </el-col>

          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12" />

          <el-col :span="24">
            <el-form-item label="角色分配" prop="roleIds">
              <el-select
                v-model="form.roleIds"
                multiple
                collapse-tags
                collapse-tags-tooltip
                filterable
                placeholder="请选择角色（至少一个）"
                style="width: 100%"
                :loading="roleLoading"
                :disabled="isEdit && (isProtectedAdmin || roleLoadFailed)"
              >
                <el-option v-for="role in roleOptions" :key="role.id" :label="role.name" :value="role.id">
                  <div style="display: flex; justify-content: space-between; gap: 12px">
                    <span>{{ role.name }}</span>
                    <span class="text-muted" style="font-size: 12px">{{ role.code }}</span>
                  </div>
                </el-option>
              </el-select>
              <div v-if="roleLoadFailed" class="form-tip" style="color: #d97706">
                当前账号缺少 system:role:query 权限，无法加载角色列表。编辑时将保留用户原有角色；新增用户请由具备角色查询权限的管理员操作。
              </div>
              <div v-else-if="isProtectedAdmin" class="form-tip">超级管理员账号的角色不可在此变更，避免误操作导致系统失去管理员。</div>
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

    <!-- 分配角色 -->
    <el-dialog v-model="roleDialogVisible" title="分配角色" width="480px" :close-on-click-modal="false" append-to-body>
      <div v-loading="roleDialogLoading">
        <div class="dialog-target">
          <span class="text-muted">用户：</span>
          <strong>{{ roleTarget ? roleTarget.nickName : '' }}</strong>
          <span v-if="roleTarget" class="text-muted">（{{ roleTarget.username }}）</span>
        </div>
        <el-form ref="roleFormRef" :model="roleForm" :rules="roleRules" label-width="80px">
          <el-form-item label="角色" prop="roleIds">
            <el-select v-model="roleForm.roleIds" multiple filterable placeholder="请选择角色（至少一个）" style="width: 100%">
              <el-option v-for="role in roleOptions" :key="role.id" :label="role.name" :value="role.id">
                <div style="display: flex; justify-content: space-between; gap: 12px">
                  <span>{{ role.name }}</span>
                  <span class="text-muted" style="font-size: 12px">{{ role.code }}</span>
                </div>
              </el-option>
            </el-select>
          </el-form-item>
        </el-form>
        <div class="form-tip">保存时会保留用户其他资料，仅更新角色关联。</div>
      </div>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="roleSaving" :disabled="roleDialogLoading" @click="submitRoleAssign">保存</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码 -->
    <el-dialog v-model="pwdDialogVisible" title="重置密码" width="460px" :close-on-click-modal="false" append-to-body>
      <div class="dialog-target">
        <span class="text-muted">用户：</span>
        <strong>{{ pwdTarget ? pwdTarget.nickName : '' }}</strong>
        <span v-if="pwdTarget" class="text-muted">（{{ pwdTarget.username }}）</span>
      </div>
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="88px" @submit.prevent="submitResetPassword">
        <el-form-item label="新密码" prop="password">
          <el-input v-model="pwdForm.password" type="password" show-password placeholder="6-32 位新密码" autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="请再次输入新密码" autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSubmitting" @click="submitResetPassword">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 用户管理：对接 /system/users 系列接口。
// 关键点：
// 1) 列表接口返回的 UserVO.roleIds 为 null，编辑/分配角色/切换状态前必须 GET /system/users/{id} 取完整信息；
// 2) 后端没有单独的状态接口，切换状态需走 PUT /system/users/{id} 并携带全部必填字段与 roleIds；
// 3) 超级管理员(id=1/username=admin) 不允许停用、删除，角色变更也在前端禁用，避免误操作锁死系统；
// 4) GET /system/roles/all 需要 system:role:query，缺少该权限的账号（如派出所所长）请求会 403，这里静默降级。
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search, OfficeBuilding } from '@element-plus/icons-vue'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import DictSelect from '@/components/DictSelect.vue'
import { listUsers, getUser, createUser, updateUser, deleteUser, resetUserPassword } from '@/api/system/user'
import { listAllRoles } from '@/api/system/role'
import { getDeptTree } from '@/api/system/dept'
import { useUserStore } from '@/stores/user'
import { hasPermi } from '@/utils/permission'
import { formatDateTime } from '@/utils/format'
import { STATUS_OPTIONS } from '@/utils/constants'

const userStore = useUserStore()
const canEditUser = computed(() => hasPermi('system:user:edit', userStore.permissions))

// ---------- 列表查询 ----------
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  username: '',
  nickName: '',
  phone: '',
  status: '',
  deptId: null
})
const list = ref([])
const total = ref(0)
const loading = ref(false)

const columns = ref([
  { prop: 'username', label: '登录账号' },
  { prop: 'nickName', label: '姓名' },
  { prop: 'policeNo', label: '警号', visible: false },
  { prop: 'phone', label: '手机号' },
  { prop: 'email', label: '邮箱', visible: false },
  { prop: 'deptName', label: '所属部门' },
  { prop: 'status', label: '状态' },
  { prop: 'loginTime', label: '最后登录', visible: false },
  { prop: 'createTime', label: '创建时间', visible: false }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

async function fetchList() {
  loading.value = true
  try {
    const data = await listUsers({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      username: query.username,
      nickName: query.nickName,
      phone: query.phone,
      status: query.status,
      deptId: query.deptId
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
  query.username = ''
  query.nickName = ''
  query.phone = ''
  query.status = ''
  query.deptId = null
  query.pageNum = 1
  if (deptTreeRef.value) deptTreeRef.value.setCurrentKey(null)
  fetchList()
}

// ---------- 部门树筛选 ----------
const deptTree = ref([])
const deptTreeAvailable = ref(false)
const deptLoading = ref(false)
const deptKeyword = ref('')
const deptTreeRef = ref(null)

function filterDeptNode(value, data) {
  if (!value) return true
  const keyword = value.trim().toLowerCase()
  return String(data.name || '').toLowerCase().includes(keyword) || String(data.code || '').toLowerCase().includes(keyword)
}

watch(deptKeyword, (value) => {
  if (deptTreeRef.value) deptTreeRef.value.filter(value)
})

async function loadDepts() {
  deptLoading.value = true
  try {
    // 部门查询需要 system:dept:query；缺少该权限时静默降级为不显示部门树，不影响用户列表
    const data = await getDeptTree({}, { silentError: true })
    deptTree.value = Array.isArray(data) ? data : []
    deptTreeAvailable.value = deptTree.value.length > 0
  } catch (error) {
    deptTree.value = []
    deptTreeAvailable.value = false
  } finally {
    deptLoading.value = false
  }
}

function handleDeptClick(data) {
  query.deptId = data.id
  query.pageNum = 1
  fetchList()
}

function handleDeptClear() {
  query.deptId = null
  if (deptTreeRef.value) deptTreeRef.value.setCurrentKey(null)
  query.pageNum = 1
  fetchList()
}

// ---------- 角色选项 ----------
const roleOptions = ref([])
const roleLoading = ref(false)
const roleLoadFailed = ref(false)

async function loadRoleOptions() {
  roleLoading.value = true
  try {
    const data = await listAllRoles({ silentError: true })
    roleOptions.value = Array.isArray(data) ? data : []
    roleLoadFailed.value = false
  } catch (error) {
    roleOptions.value = []
    roleLoadFailed.value = true
  } finally {
    roleLoading.value = false
  }
}

function isSuperAdminRow(row) {
  return !!row && (row.id === 1 || row.username === 'admin')
}

// ---------- 新增 / 编辑 ----------
const dialogVisible = ref(false)
const dialogMode = ref('create')
const dialogLoading = ref(false)
const submitting = ref(false)
const formRef = ref(null)

function createInitialForm() {
  return {
    id: null,
    deptId: null,
    username: '',
    password: '',
    nickName: '',
    policeNo: '',
    phone: '',
    email: '',
    sex: '0',
    status: '0',
    remark: '',
    roleIds: []
  }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑用户' : '新增用户'))
const isProtectedAdmin = computed(() => isEdit.value && (form.id === 1 || form.username === 'admin'))

const formRules = {
  deptId: [{ required: true, message: '请选择所属部门', trigger: 'change' }],
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    { pattern: /^[a-zA-Z][a-zA-Z0-9_]{2,31}$/, message: '以字母开头，由字母、数字、下划线组成，长度 3-32', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度需在 6-32 位之间', trigger: 'blur' }
  ],
  nickName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
  roleIds: [{ type: 'array', required: true, min: 1, message: '至少分配一个角色', trigger: 'change' }]
}

function clearValidateSafely(formInstance) {
  nextTick(() => {
    if (formInstance) formInstance.clearValidate()
  })
}

function openCreate() {
  dialogMode.value = 'create'
  Object.assign(form, createInitialForm(), {
    deptId: query.deptId || userStore.user.deptId || null
  })
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
}

async function openEdit(row) {
  dialogMode.value = 'edit'
  Object.assign(form, createInitialForm(), {
    id: row.id,
    deptId: row.deptId,
    username: row.username || '',
    nickName: row.nickName || '',
    policeNo: row.policeNo || '',
    phone: row.phone || '',
    email: row.email || '',
    sex: row.sex || '0',
    status: row.status || '0',
    remark: row.remark || '',
    roleIds: []
  })
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
  dialogLoading.value = true
  try {
    // 列表接口不回填 roleIds，必须取详情拿到完整字段与角色 ID
    const detail = await getUser(row.id)
    Object.assign(form, {
      id: detail.id,
      deptId: detail.deptId,
      username: detail.username || '',
      nickName: detail.nickName || '',
      policeNo: detail.policeNo || '',
      phone: detail.phone || '',
      email: detail.email || '',
      sex: detail.sex || '0',
      status: detail.status || '0',
      remark: detail.remark || '',
      roleIds: Array.isArray(detail.roleIds) ? detail.roleIds.map(Number) : []
    })
  } catch (error) {
    dialogVisible.value = false
  } finally {
    dialogLoading.value = false
  }
}

function trimText(value) {
  return (value || '').trim()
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
      // UserUpdateRequest 不含 username/password；空串用于清空可选的 phone/email 等字段
      await updateUser(form.id, {
        deptId: form.deptId,
        nickName: trimText(form.nickName),
        policeNo: trimText(form.policeNo),
        phone: trimText(form.phone),
        email: trimText(form.email),
        sex: form.sex || '0',
        status: form.status || '0',
        remark: trimText(form.remark),
        roleIds: [...form.roleIds]
      })
      ElMessage.success('用户修改成功')
    } else {
      await createUser({
        deptId: form.deptId,
        username: trimText(form.username),
        password: form.password,
        nickName: trimText(form.nickName),
        policeNo: trimText(form.policeNo),
        phone: trimText(form.phone),
        email: trimText(form.email),
        sex: form.sex || '0',
        status: form.status || '0',
        remark: trimText(form.remark),
        roleIds: [...form.roleIds]
      })
      ElMessage.success('用户新增成功')
      query.pageNum = 1
    }
    dialogVisible.value = false
    fetchList()
  } catch (error) {
    // 错误提示由请求拦截器统一处理
  } finally {
    submitting.value = false
  }
}

// ---------- 状态开关 ----------
async function handleStatusChange(row) {
  const nextStatus = row.status === '0' ? '1' : '0'
  row._statusLoading = true
  try {
    const detail = await getUser(row.id)
    await updateUser(row.id, {
      deptId: detail.deptId,
      nickName: detail.nickName || '',
      policeNo: detail.policeNo || '',
      phone: detail.phone || '',
      email: detail.email || '',
      sex: detail.sex || '0',
      status: nextStatus,
      remark: detail.remark || '',
      roleIds: Array.isArray(detail.roleIds) ? detail.roleIds : []
    })
    ElMessage.success(nextStatus === '0' ? '用户已启用' : '用户已停用')
    return true
  } catch (error) {
    return false
  } finally {
    row._statusLoading = false
  }
}

// ---------- 分配角色 ----------
const roleDialogVisible = ref(false)
const roleDialogLoading = ref(false)
const roleSaving = ref(false)
const roleFormRef = ref(null)
const roleTarget = ref(null)
const roleForm = reactive({ roleIds: [] })
let roleTargetDetail = null

const roleRules = {
  roleIds: [{ type: 'array', required: true, min: 1, message: '至少分配一个角色', trigger: 'change' }]
}

async function openRoleAssign(row) {
  if (roleLoadFailed.value || roleOptions.value.length === 0) {
    ElMessage.warning('无法加载角色列表，暂不能分配角色')
    return
  }
  roleTarget.value = row
  roleTargetDetail = null
  roleForm.roleIds = []
  roleDialogVisible.value = true
  clearValidateSafely(roleFormRef.value)
  roleDialogLoading.value = true
  try {
    const detail = await getUser(row.id)
    roleTargetDetail = detail
    roleForm.roleIds = Array.isArray(detail.roleIds) ? detail.roleIds.map(Number) : []
  } catch (error) {
    roleDialogVisible.value = false
  } finally {
    roleDialogLoading.value = false
  }
}

async function submitRoleAssign() {
  if (!roleFormRef.value || !roleTargetDetail || roleSaving.value) return
  try {
    await roleFormRef.value.validate()
  } catch (error) {
    return
  }
  roleSaving.value = true
  try {
    const detail = roleTargetDetail
    // PUT 是整体更新：除 roleIds 外必须带上详情里的全部字段，否则必填校验会失败
    await updateUser(detail.id, {
      deptId: detail.deptId,
      nickName: detail.nickName || '',
      policeNo: detail.policeNo || '',
      phone: detail.phone || '',
      email: detail.email || '',
      sex: detail.sex || '0',
      status: detail.status || '0',
      remark: detail.remark || '',
      roleIds: [...roleForm.roleIds]
    })
    ElMessage.success('角色分配成功')
    roleDialogVisible.value = false
    fetchList()
  } catch (error) {
    // 拦截器已提示
  } finally {
    roleSaving.value = false
  }
}

// ---------- 重置密码 ----------
const pwdDialogVisible = ref(false)
const pwdSubmitting = ref(false)
const pwdFormRef = ref(null)
const pwdTarget = ref(null)
const pwdForm = reactive({ password: '', confirmPassword: '' })

const pwdRules = {
  password: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度需在 6-32 位之间', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.password) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur'
    }
  ]
}

function openResetPassword(row) {
  pwdTarget.value = row
  pwdForm.password = ''
  pwdForm.confirmPassword = ''
  pwdDialogVisible.value = true
  clearValidateSafely(pwdFormRef.value)
}

async function submitResetPassword() {
  if (!pwdFormRef.value || !pwdTarget.value || pwdSubmitting.value) return
  try {
    await pwdFormRef.value.validate()
  } catch (error) {
    return
  }
  pwdSubmitting.value = true
  try {
    await resetUserPassword(pwdTarget.value.id, { password: pwdForm.password })
    ElMessage.success('密码已重置')
    pwdDialogVisible.value = false
  } catch (error) {
    // 拦截器已提示
  } finally {
    pwdSubmitting.value = false
  }
}

// ---------- 删除 ----------
const deletingId = ref(null)

async function handleDelete(row) {
  deletingId.value = row.id
  try {
    await deleteUser(row.id)
    ElMessage.success('用户删除成功')
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
  } catch (error) {
    // 拦截器已提示
  } finally {
    deletingId.value = null
  }
}

onMounted(() => {
  loadDepts()
  loadRoleOptions()
  fetchList()
})
</script>

<style scoped>
.user-layout {
  display: flex;
  align-items: stretch;
  gap: 12px;
  min-height: calc(100vh - var(--sp-header-height) - 32px);
}

.dept-panel {
  display: flex;
  flex: 0 0 220px;
  flex-direction: column;
  width: 220px;
  min-height: 420px;
  padding: 14px;
}

.dept-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.dept-panel-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
}

.dept-all {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 10px;
  margin-top: 10px;
  font-size: 13.5px;
  color: #4b5b70;
  cursor: pointer;
  border-radius: 7px;
  transition: background 0.15s ease, color 0.15s ease;
}

.dept-all:hover {
  color: var(--el-color-primary);
  background: #f2f6ff;
}

.dept-all.active {
  font-weight: 500;
  color: var(--el-color-primary);
  background: #eaf1ff;
}

.dept-tree-wrap {
  flex: 1;
  min-height: 0;
  margin-top: 6px;
}

.dept-tree-wrap :deep(.el-tree) {
  background: transparent;
}

.dept-tree-wrap :deep(.el-tree-node__content) {
  height: 34px;
  border-radius: 6px;
}

.dept-tree-wrap :deep(.el-tree-node__content:hover) {
  background: #f5f8ff;
}

.dept-tree-wrap :deep(.el-tree--highlight-current .el-tree-node.is-current > .el-tree-node__content) {
  color: var(--el-color-primary);
  background: #eaf1ff;
}

.dept-node {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  min-width: 0;
  padding-right: 6px;
  font-size: 13.5px;
}

.dept-node-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.dialog-target {
  padding: 8px 12px;
  margin-bottom: 16px;
  font-size: 13.5px;
  background: #f5f8fc;
  border-radius: 7px;
}

@media (max-width: 1100px) {
  .user-layout {
    flex-direction: column;
    min-height: 0;
  }

  .dept-panel {
    flex-basis: auto;
    width: 100%;
    min-height: 0;
    max-height: 280px;
  }
}
</style>
