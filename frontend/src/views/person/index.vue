<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="姓名" prop="name">
          <el-input v-model="query.name" placeholder="姓名（模糊）" clearable style="width: 130px" />
        </el-form-item>
        <el-form-item label="人员编号" prop="code">
          <el-input v-model="query.code" placeholder="人员编号" clearable style="width: 140px" />
        </el-form-item>
        <el-form-item label="身份证号" prop="idNumber">
          <el-input v-model="query.idNumber" placeholder="精确匹配（完整身份证号）" clearable style="width: 210px" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="query.phone" placeholder="精确匹配（完整手机号）" clearable style="width: 170px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="人员类别" prop="personType">
          <DictSelect v-model="query.personType" type="PERSON_TYPE" placeholder="全部" style="width: 130px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="风险等级" prop="riskLevel">
          <DictSelect v-model="query.riskLevel" type="RISK_LEVEL" placeholder="全部" style="width: 110px" />
        </el-form-item>
        <el-form-item v-if="!collapsed && deptReady" label="管辖部门">
          <el-tree-select
            v-model="query.deptId"
            :data="deptTree"
            node-key="id"
            :props="deptProps"
            check-strictly
            default-expand-all
            :render-after-expand="false"
            clearable
            filterable
            placeholder="全部部门"
            style="width: 170px"
          />
        </el-form-item>
      </template>
    </SearchForm>

    <div class="table-card">
      <TableToolbar
        v-model:columns="columns"
        show-add
        add-permi="person:add"
        show-export
        export-permi="person:export"
        :exporting="exporting"
        :refreshing="loading"
        @add="openCreate"
        @export="handleExport"
        @refresh="fetchList"
      >
        <el-tooltip
          :content="canSensitive ? '当前账号拥有 person:sensitive 权限，敏感字段显示后端返回的明文' : '当前账号无 person:sensitive 权限，身份证号、手机号、住址由后端脱敏返回'"
          placement="top"
        >
          <el-tag :type="canSensitive ? 'success' : 'info'" effect="plain" size="small">
            {{ canSensitive ? '敏感信息：明文可见' : '敏感信息：已脱敏' }}
          </el-tag>
        </el-tooltip>
      </TableToolbar>

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无人员数据">
        <el-table-column v-if="showCol('code')" prop="code" label="人员编号" width="140" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code || '-' }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('name')" prop="name" label="姓名" width="100" show-overflow-tooltip />
        <el-table-column v-if="showCol('gender')" prop="gender" label="性别" width="76" align="center">
          <template #default="{ row }"><DictTag type="GENDER" :value="row.gender" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('idNumber')" prop="idNumber" label="身份证号" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.idNumber || '-' }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('phone')" prop="phone" label="手机号" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('personType')" prop="personType" label="人员类别" width="100" align="center">
          <template #default="{ row }"><DictTag type="PERSON_TYPE" :value="row.personType" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('riskLevel')" prop="riskLevel" label="风险等级" width="90" align="center">
          <template #default="{ row }"><DictTag type="RISK_LEVEL" :value="row.riskLevel" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('deptName')" prop="deptName" label="管辖部门" min-width="130" show-overflow-tooltip />
        <el-table-column v-if="showCol('createTime')" prop="createTime" label="创建时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button v-has-permi="'person:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <ConfirmButton
                v-has-permi="'person:delete'"
                :message="'确定删除人员「' + (row.name || row.code || '') + '」吗？若该人员已被案件关联将无法删除。'"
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
        :disabled="loading"
        @change="fetchList"
      />
    </div>

    <!-- 新增 / 编辑人员 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="760px" :close-on-click-modal="false" append-to-body>
      <el-alert
        v-if="!isEdit"
        type="info"
        :closable="false"
        show-icon
        title="人员编号由系统自动生成；身份证号、手机号选填，填写后后端会校验格式并查重；管辖部门不选默认取当前登录人部门。"
        style="margin-bottom: 12px"
      />
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="formRules" label-width="92px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="姓名" prop="name">
              <el-input v-model="form.name" placeholder="请输入姓名" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="性别" prop="gender">
              <!-- GENDER 字典值字典：库中存 value（0/1/2），因此绑定 value 字段 -->
              <DictSelect v-model="form.gender" type="GENDER" value-field="value" :clearable="false" placeholder="请选择性别" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="人员类别" prop="personType">
              <DictSelect v-model="form.personType" type="PERSON_TYPE" :clearable="false" placeholder="请选择人员类别" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="风险等级" prop="riskLevel">
              <DictSelect v-model="form.riskLevel" type="RISK_LEVEL" :clearable="false" placeholder="请选择风险等级" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="身份证号" prop="idNumber">
              <el-input v-model="form.idNumber" :placeholder="isEdit ? '留空表示保持原值' : '选填，18 位身份证号'" maxlength="18" />
              <div v-if="isEdit" class="form-tip">
                当前：{{ editCurrent.idNumber || '未登记' }}；留空保持原值，填写则更新为新的 18 位身份证号。
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" :placeholder="isEdit ? '留空表示保持原值' : '选填，11 位手机号'" maxlength="11" />
              <div v-if="isEdit" class="form-tip">
                当前：{{ editCurrent.phone || '未登记' }}；留空保持原值，填写则更新为新的 11 位手机号。
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="住址" prop="address">
              <el-input v-model="form.address" :placeholder="isEdit && !canSensitive ? '留空表示保持原值' : '选填，详细住址'" maxlength="255" show-word-limit />
              <div v-if="isEdit && !canSensitive" class="form-tip">
                当前账号无敏感信息查看权限，后端返回的住址为掩码，因此不回填；留空表示保持原值，填写则覆盖。
              </div>
              <div v-else-if="isEdit && canSensitive" class="form-tip">已回填后端返回的明文住址；清空后保存将清空住址。</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="deptReady" label="管辖部门" prop="deptId">
              <el-tree-select
                v-model="form.deptId"
                :data="deptTree"
                node-key="id"
                :props="deptProps"
                check-strictly
                default-expand-all
                :render-after-expand="false"
                clearable
                filterable
                placeholder="不选默认当前登录人部门"
                style="width: 100%"
              />
            </el-form-item>
            <el-form-item v-else label="管辖部门">
              <span class="text-muted">{{ form.deptName || '默认当前登录人部门' }}</span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="选填" maxlength="500" show-word-limit />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" :disabled="dialogLoading" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 人员详情 -->
    <el-drawer v-model="detailVisible" title="人员详情" size="640px" append-to-body>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-alert
            :type="canSensitive ? 'success' : 'info'"
            :closable="false"
            show-icon
            :title="canSensitive
              ? '当前账号拥有 person:sensitive 权限，以下身份证号、手机号、住址为后端返回的明文。'
              : '当前账号无 person:sensitive 权限，以下身份证号、手机号、住址已由后端脱敏。'"
            style="margin-bottom: 12px"
          />
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="人员编号">
              <span class="code-text">{{ detail.code || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="姓名">{{ detail.name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="性别">
              <DictTag type="GENDER" :value="detail.gender" />
            </el-descriptions-item>
            <el-descriptions-item label="人员类别">
              <DictTag type="PERSON_TYPE" :value="detail.personType" />
            </el-descriptions-item>
            <el-descriptions-item label="风险等级">
              <DictTag type="RISK_LEVEL" :value="detail.riskLevel" />
            </el-descriptions-item>
            <el-descriptions-item label="管辖部门">{{ detail.deptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="身份证号" :span="2">{{ detail.idNumber || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号" :span="2">{{ detail.phone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="住址" :span="2">
              <span class="pre-wrap">{{ detail.address || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">
              <span class="pre-wrap">{{ detail.remark || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="创建时间" :span="2">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
          </el-descriptions>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无详情数据" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
// 人员管理：对接 /persons 系列接口。
// 关键约定：
// 1) 身份证号、手机号、住址由后端按 person:sensitive 权限决定明文或掩码，前端原样展示，不做任何脱敏/拼接；
// 2) 身份证号、手机号查询为精确匹配（后端换算摘要后走哈希列），提示用户填写完整号码；
// 3) 编辑时身份证号/手机号留空表示保持原值；无 person:sensitive 权限时后端返回的是掩码住址，
//    表单不回填住址且留空不提交，避免把掩码或空串回写覆盖真实数据；
// 4) 删除时若人员已被案件关联，后端会拒绝并返回「该人员已被案件关联，无法删除」，由拦截器提示；
// 5) 导出由后端按当前账号权限脱敏后输出文件流。
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import DictSelect from '@/components/DictSelect.vue'
import DictTag from '@/components/DictTag.vue'
import {
  listPersons,
  getPerson,
  createPerson,
  updatePerson,
  deletePerson,
  exportPersons
} from '@/api/biz/person'
import { getDeptTree } from '@/api/system/dept'
import { useUserStore } from '@/stores/user'
import { hasPermi } from '@/utils/permission'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'PersonPage' })

const userStore = useUserStore()
const canSensitive = computed(() => hasPermi('person:sensitive', userStore.permissions))

// ---------- 列表查询 ----------
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  name: '',
  code: '',
  idNumber: '',
  phone: '',
  personType: '',
  riskLevel: '',
  deptId: null
})
const list = ref([])
const total = ref(0)
const loading = ref(false)

const columns = ref([
  { prop: 'code', label: '人员编号' },
  { prop: 'name', label: '姓名' },
  { prop: 'gender', label: '性别' },
  { prop: 'idNumber', label: '身份证号' },
  { prop: 'phone', label: '手机号' },
  { prop: 'personType', label: '人员类别' },
  { prop: 'riskLevel', label: '风险等级' },
  { prop: 'deptName', label: '管辖部门' },
  { prop: 'createTime', label: '创建时间', visible: false }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

function buildFilterParams() {
  return {
    name: query.name,
    code: query.code,
    // 精确匹配：后端把明文换算成摘要后查询，不需要也不应传掩码
    idNumber: query.idNumber,
    phone: query.phone,
    personType: query.personType,
    riskLevel: query.riskLevel,
    deptId: query.deptId
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await listPersons({ pageNum: query.pageNum, pageSize: query.pageSize, ...buildFilterParams() })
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
  query.name = ''
  query.code = ''
  query.idNumber = ''
  query.phone = ''
  query.personType = ''
  query.riskLevel = ''
  query.deptId = null
  query.pageNum = 1
  fetchList()
}

// ---------- 部门树 ----------
const deptTree = ref([])
const deptReady = ref(false)
const deptProps = { label: 'name', children: 'children' }

async function loadDeptTree() {
  try {
    const data = await getDeptTree({}, { silentError: true })
    deptTree.value = Array.isArray(data) ? data : []
    deptReady.value = deptTree.value.length > 0
  } catch (error) {
    deptTree.value = []
    deptReady.value = false
  }
}

// ---------- 新增 / 编辑 ----------
const dialogVisible = ref(false)
const dialogMode = ref('create')
const dialogLoading = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const editCurrent = reactive({ idNumber: '', phone: '' })

function createInitialForm() {
  return {
    id: null,
    name: '',
    gender: '0',
    personType: '',
    riskLevel: 'LOW',
    idNumber: '',
    phone: '',
    address: '',
    deptId: null,
    deptName: '',
    remark: ''
  }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑人员' : '新增人员'))

// 与后端 PersonCreateRequest / PersonUpdateRequest 的正则保持一致；空值表示不登记或保持原值
const ID_NUMBER_REGEX = /^[1-9]\d{5}(18|19|20)\d{2}((0[1-9])|(1[0-2]))(([0-2][1-9])|10|20|30|31)\d{3}[0-9Xx]$/
const PHONE_REGEX = /^1[3-9]\d{9}$/

function validateOptionalIdNumber(rule, value, callback) {
  const text = (value || '').trim()
  if (!text) return callback()
  if (!ID_NUMBER_REGEX.test(text)) return callback(new Error('身份证号格式不正确（需为 18 位有效格式）'))
  callback()
}

function validateOptionalPhone(rule, value, callback) {
  const text = (value || '').trim()
  if (!text) return callback()
  if (!PHONE_REGEX.test(text)) return callback(new Error('手机号格式不正确（需为 11 位大陆手机号）'))
  callback()
}

const formRules = {
  name: [
    { required: true, message: '请输入姓名', trigger: 'blur' },
    { max: 50, message: '姓名长度不能超过 50', trigger: 'blur' }
  ],
  gender: [{ required: true, message: '请选择性别', trigger: 'change' }],
  personType: [{ required: true, message: '请选择人员类别', trigger: 'change' }],
  idNumber: [{ validator: validateOptionalIdNumber, trigger: 'blur' }],
  phone: [{ validator: validateOptionalPhone, trigger: 'blur' }],
  address: [{ max: 255, message: '住址长度不能超过 255', trigger: 'blur' }],
  remark: [{ max: 500, message: '备注长度不能超过 500', trigger: 'blur' }]
}

function clearValidateSafely(formInstance) {
  nextTick(() => {
    if (formInstance) formInstance.clearValidate()
  })
}

function trimText(value) {
  return (value || '').trim()
}

function fillFormFromRecord(record) {
  Object.assign(form, createInitialForm(), {
    id: record.id,
    name: record.name || '',
    gender: record.gender || '0',
    personType: record.personType || '',
    riskLevel: record.riskLevel || 'LOW',
    // 身份证号、手机号编辑时不回填（留空表示保持原值）
    idNumber: '',
    phone: '',
    // 住址是敏感字段：无权限时后端返回掩码，不能回填，否则提交会把掩码写入库
    address: canSensitive.value ? (record.address || '') : '',
    deptId: record.deptId === undefined ? null : record.deptId,
    deptName: record.deptName || '',
    remark: record.remark || ''
  })
  editCurrent.idNumber = record.idNumber || ''
  editCurrent.phone = record.phone || ''
}

function openCreate() {
  dialogMode.value = 'create'
  Object.assign(form, createInitialForm(), { deptId: query.deptId || null })
  editCurrent.idNumber = ''
  editCurrent.phone = ''
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
}

async function openEdit(row) {
  dialogMode.value = 'edit'
  fillFormFromRecord(row)
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
  dialogLoading.value = true
  try {
    const detail = await getPerson(row.id)
    fillFormFromRecord(detail)
  } catch (error) {
    dialogVisible.value = false
  } finally {
    dialogLoading.value = false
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
    const idNumber = trimText(form.idNumber).toUpperCase()
    const phone = trimText(form.phone)
    const address = trimText(form.address)
    const payload = {
      name: trimText(form.name),
      gender: form.gender || '0',
      personType: form.personType,
      riskLevel: form.riskLevel || 'LOW',
      remark: trimText(form.remark)
    }
    // 身份证号/手机号留空不传该字段：新增时不登记，编辑时后端保持原值
    if (idNumber) payload.idNumber = idNumber
    if (phone) payload.phone = phone
    // 住址同理：编辑且无敏感权限时表单为空，留空不传避免清空原住址
    if (!isEdit.value) {
      payload.address = address
    } else if (canSensitive.value || address) {
      payload.address = address
    }
    if (form.deptId !== null && form.deptId !== undefined && form.deptId !== '') payload.deptId = form.deptId

    if (isEdit.value) {
      await updatePerson(form.id, payload)
      ElMessage.success('人员修改成功')
    } else {
      await createPerson(payload)
      ElMessage.success('人员新增成功')
      query.pageNum = 1
    }
    dialogVisible.value = false
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === form.id) loadDetail(form.id)
  } catch (error) {
    // 错误提示由请求拦截器统一处理（含身份证号/手机号重复等）
  } finally {
    submitting.value = false
  }
}

// ---------- 详情 ----------
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

async function loadDetail(id) {
  detailLoading.value = true
  try {
    detail.value = await getPerson(id)
  } catch (error) {
    detail.value = null
  } finally {
    detailLoading.value = false
  }
}

function openDetail(row) {
  detail.value = null
  detailVisible.value = true
  loadDetail(row.id)
}

// ---------- 删除 ----------
const deletingId = ref(null)

async function handleDelete(row) {
  deletingId.value = row.id
  try {
    await deletePerson(row.id)
    ElMessage.success('人员删除成功')
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === row.id) detailVisible.value = false
  } catch (error) {
    // 拦截器已提示（如「该人员已被案件关联，无法删除」）
  } finally {
    deletingId.value = null
  }
}

// ---------- 导出 ----------
const exporting = ref(false)

function parseFileName(disposition, fallback) {
  if (disposition) {
    const star = /filename\*\s*=\s*(?:UTF-8|utf-8)''([^;]+)/i.exec(disposition)
    if (star && star[1]) {
      try {
        return decodeURIComponent(star[1].trim().replace(/^"|"$/g, ''))
      } catch (error) {
        // 解码失败时回退默认文件名
      }
    }
    const plain = /filename\s*=\s*"?([^";]+)"?/i.exec(disposition)
    if (plain && plain[1]) {
      const raw = plain[1].trim().replace(/^"|"$/g, '')
      try {
        return decodeURIComponent(raw)
      } catch (error) {
        return raw
      }
    }
  }
  return fallback
}

function saveBlob(blob, fileName) {
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  link.style.display = 'none'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  window.setTimeout(() => window.URL.revokeObjectURL(url), 1500)
}

async function handleExport() {
  if (exporting.value) return
  exporting.value = true
  try {
    const response = await exportPersons(buildFilterParams())
    const blob = response && response.data
    if (!(blob instanceof Blob) || blob.size === 0) {
      ElMessage.warning('导出数据为空或导出失败')
      return
    }
    if (blob.type && blob.type.indexOf('application/json') !== -1) {
      let message = '导出失败，请稍后重试'
      try {
        const body = JSON.parse(await blob.text())
        if (body && body.message) message = body.message
      } catch (error) {
        // 非 JSON 内容按默认提示
      }
      ElMessage.error(message)
      return
    }
    const disposition = response.headers && (response.headers['content-disposition'] || response.headers['Content-Disposition'])
    const fallback = '人员数据_' + dayjs().format('YYYYMMDDHHmmss') + '.xlsx'
    saveBlob(blob, parseFileName(disposition, fallback))
    ElMessage.success('导出已开始，请留意浏览器下载')
  } catch (error) {
    // 拦截器已提示
  } finally {
    exporting.value = false
  }
}

onMounted(() => {
  loadDeptTree()
  fetchList()
})
</script>

<style scoped>
.detail-body {
  min-height: 200px;
}

.pre-wrap {
  white-space: pre-wrap;
  word-break: break-word;
}

:deep(.el-drawer__body) {
  padding-top: 12px;
}
</style>
