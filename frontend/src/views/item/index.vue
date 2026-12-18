<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="物品名称" prop="name">
          <el-input v-model="query.name" placeholder="物品名称" clearable style="width: 150px" />
        </el-form-item>
        <el-form-item label="物品编号" prop="code">
          <el-input v-model="query.code" placeholder="物品编号" clearable style="width: 140px" />
        </el-form-item>
        <el-form-item label="物品类别" prop="itemType">
          <DictSelect v-model="query.itemType" type="ITEM_TYPE" placeholder="全部" style="width: 120px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="物品状态" prop="status">
          <DictSelect v-model="query.status" type="ITEM_STATUS" placeholder="全部" style="width: 120px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="所属案件" prop="caseId">
          <el-select v-model="query.caseId" placeholder="全部案件" clearable filterable style="width: 230px">
            <el-option v-for="c in caseOptions" :key="c.id" :label="caseOptionLabel(c)" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!collapsed && deptReady" label="保管部门">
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
        add-permi="item:add"
        :refreshing="loading"
        @add="openCreate"
        @refresh="fetchList"
      />

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无物品数据">
        <el-table-column v-if="showCol('code')" prop="code" label="物品编号" width="140" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code || '-' }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('name')" prop="name" label="物品名称" min-width="150" show-overflow-tooltip />
        <el-table-column v-if="showCol('itemType')" prop="itemType" label="类别" width="86" align="center">
          <template #default="{ row }"><DictTag type="ITEM_TYPE" :value="row.itemType" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('quantity')" prop="quantity" label="数量" width="80" align="center">
          <template #default="{ row }">{{ row.quantity === null || row.quantity === undefined ? '-' : row.quantity }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('value')" prop="value" label="价值" width="120" align="right">
          <template #default="{ row }">{{ row.value === null || row.value === undefined ? '-' : '¥' + formatMoney(row.value) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="88" align="center">
          <template #default="{ row }"><DictTag type="ITEM_STATUS" :value="row.status" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('caseName')" prop="caseName" label="所属案件" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.caseName || '-' }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('keeper')" prop="keeper" label="保管人" width="96" show-overflow-tooltip>
          <template #default="{ row }">{{ row.keeper || '-' }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('registerTime')" prop="registerTime" label="登记时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.registerTime) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('deptName')" prop="deptName" label="保管部门" min-width="130" show-overflow-tooltip />
        <el-table-column label="操作" width="170" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button v-has-permi="'item:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <ConfirmButton
                v-has-permi="'item:delete'"
                :message="'确定删除物品「' + (row.name || row.code || '') + '」吗？删除后不可恢复。'"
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

    <!-- 新增 / 编辑物品 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="780px" :close-on-click-modal="false" append-to-body>
      <el-alert
        v-if="!isEdit"
        type="info"
        :closable="false"
        show-icon
        title="物品编号由系统自动生成；数量需为不小于 1 的整数，价值不能小于 0；所属案件可为空；保管部门不选时默认取当前登录人部门。"
        style="margin-bottom: 12px"
      />
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="formRules" label-width="92px">
        <el-row :gutter="16">
          <el-col :span="24">
            <el-form-item label="物品名称" prop="name">
              <el-input v-model="form.name" placeholder="请输入物品名称" maxlength="100" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物品类别" prop="itemType">
              <DictSelect v-model="form.itemType" type="ITEM_TYPE" :clearable="false" placeholder="请选择物品类别" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物品状态" prop="status">
              <DictSelect v-model="form.status" type="ITEM_STATUS" :clearable="false" placeholder="请选择物品状态" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="数量" prop="quantity">
              <el-input-number
                v-model="form.quantity"
                :min="1"
                :max="999999"
                :precision="0"
                :step="1"
                :controls="false"
                placeholder="请输入数量（≥ 1）"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="价值（元）" prop="value">
              <el-input-number
                v-model="form.value"
                :min="0"
                :max="9999999999.99"
                :precision="2"
                :step="1"
                :controls="false"
                placeholder="请输入价值（≥ 0）"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="所属案件" prop="caseId">
              <el-select
                v-model="form.caseId"
                :placeholder="caseOptionsFailed ? '暂无法加载案件列表' : '选填，可不关联案件'"
                clearable
                filterable
                style="width: 100%"
              >
                <el-option v-for="c in caseOptions" :key="c.id" :label="caseOptionLabel(c)" :value="c.id" />
              </el-select>
              <div class="form-tip">案件下拉复用案件列表接口的前 50 条（当前账号可见范围内）；如未找到目标案件，可留空或先在案件管理中确认。</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="保管人" prop="keeper">
              <el-input v-model="form.keeper" placeholder="选填" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="登记时间" prop="registerTime">
              <el-date-picker
                v-model="form.registerTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="不选默认当前时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="deptReady" label="保管部门" prop="deptId">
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
            <el-form-item v-else label="保管部门">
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

    <!-- 物品详情 -->
    <el-drawer v-model="detailVisible" title="物品详情" size="620px" append-to-body>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="物品编号">
              <span class="code-text">{{ detail.code || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="物品名称">{{ detail.name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="物品类别">
              <DictTag type="ITEM_TYPE" :value="detail.itemType" />
            </el-descriptions-item>
            <el-descriptions-item label="物品状态">
              <DictTag type="ITEM_STATUS" :value="detail.status" />
            </el-descriptions-item>
            <el-descriptions-item label="数量">{{ detail.quantity === null || detail.quantity === undefined ? '-' : detail.quantity }}</el-descriptions-item>
            <el-descriptions-item label="价值">
              {{ detail.value === null || detail.value === undefined ? '-' : '¥' + formatMoney(detail.value) }}
            </el-descriptions-item>
            <el-descriptions-item label="所属案件" :span="2">{{ detail.caseName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="保管人">{{ detail.keeper || '-' }}</el-descriptions-item>
            <el-descriptions-item label="保管部门">{{ detail.deptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="登记时间">{{ formatDateTime(detail.registerTime) }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">
              <span class="pre-wrap">{{ detail.remark || '-' }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无详情数据" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
// 物品管理：对接 /items 系列接口。
// 关键约定：
// 1) 编号由号段发号器生成，新增/编辑不传 code；数量 >= 1，价值 >= 0 且最多 10 位整数、2 位小数；
// 2) 所属案件可为空；后端没有案件 options 接口，这里按约定复用 GET /cases?pageNum=1&pageSize=50，
//    并把编辑当前物品已关联的案件（caseName）合并进选项，避免下拉只显示案件 ID；
// 3) 登记时间等 LocalDateTime 字段统一用 yyyy-MM-dd HH:mm:ss 提交；
// 4) 部门树依赖 system:dept:query，无权限时静默降级隐藏部门选择。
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
  listItems,
  getItem,
  createItem,
  updateItem,
  deleteItem
} from '@/api/biz/item'
import { listCases } from '@/api/biz/case'
import { getDeptTree } from '@/api/system/dept'
import { formatDateTime, formatMoney } from '@/utils/format'

defineOptions({ name: 'ItemPage' })

// ---------- 列表查询 ----------
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  name: '',
  code: '',
  itemType: '',
  status: '',
  caseId: null,
  deptId: null
})
const list = ref([])
const total = ref(0)
const loading = ref(false)

const columns = ref([
  { prop: 'code', label: '物品编号' },
  { prop: 'name', label: '物品名称' },
  { prop: 'itemType', label: '类别' },
  { prop: 'quantity', label: '数量' },
  { prop: 'value', label: '价值' },
  { prop: 'status', label: '状态' },
  { prop: 'caseName', label: '所属案件' },
  { prop: 'keeper', label: '保管人' },
  { prop: 'registerTime', label: '登记时间' },
  { prop: 'deptName', label: '保管部门' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

function buildFilterParams() {
  return {
    name: query.name,
    code: query.code,
    itemType: query.itemType,
    status: query.status,
    caseId: query.caseId,
    deptId: query.deptId
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await listItems({ pageNum: query.pageNum, pageSize: query.pageSize, ...buildFilterParams() })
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
  query.itemType = ''
  query.status = ''
  query.caseId = null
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

// ---------- 案件下拉选项 ----------
const caseOptions = ref([])
const caseOptionsFailed = ref(false)

function caseOptionLabel(item) {
  if (!item) return ''
  const name = item.name || '案件 #' + item.id
  return name + (item.code ? '（' + item.code + '）' : '')
}

function ensureCaseOption(id, caseName) {
  if (id === null || id === undefined) return
  if (caseOptions.value.some((item) => item.id === id)) return
  caseOptions.value = [...caseOptions.value, { id, name: caseName || '案件 #' + id, code: '' }]
}

async function loadCaseOptions() {
  try {
    // 后端无案件 options 接口，按约定使用案件列表前 50 条
    const data = await listCases({ pageNum: 1, pageSize: 50 }, { silentError: true })
    const records = Array.isArray(data && data.records) ? data.records : []
    const fetched = records.map((r) => ({ id: r.id, name: r.name || '', code: r.code || '' }))
    // 合并编辑时回填的兜底选项，避免刚加的当前案件被覆盖
    const fallback = caseOptions.value.filter((item) => !fetched.some((x) => x.id === item.id))
    caseOptions.value = [...fetched, ...fallback]
    caseOptionsFailed.value = false
  } catch (error) {
    caseOptionsFailed.value = true
  }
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
    name: '',
    itemType: '',
    quantity: 1,
    value: null,
    status: 'IN_STOCK',
    caseId: null,
    keeper: '',
    registerTime: dayjs().format('YYYY-MM-DD HH:mm:ss'),
    deptId: null,
    deptName: '',
    remark: ''
  }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑物品' : '新增物品'))

const formRules = {
  name: [
    { required: true, message: '请输入物品名称', trigger: 'blur' },
    { max: 100, message: '物品名称长度不能超过 100', trigger: 'blur' }
  ],
  itemType: [{ required: true, message: '请选择物品类别', trigger: 'change' }],
  quantity: [
    {
      validator: (rule, value, callback) => {
        if (value === null || value === undefined || value === '') return callback(new Error('请输入数量'))
        const num = Number(value)
        if (!Number.isInteger(num) || num < 1) return callback(new Error('数量必须为不小于 1 的整数'))
        callback()
      },
      trigger: 'change'
    }
  ],
  value: [
    {
      validator: (rule, value, callback) => {
        if (value === null || value === undefined || value === '') return callback(new Error('请输入价值'))
        const num = Number(value)
        if (!Number.isFinite(num)) return callback(new Error('价值必须为数字'))
        if (num < 0) return callback(new Error('价值不能小于 0'))
        if (num > 9999999999.99) return callback(new Error('价值最多 10 位整数、2 位小数'))
        callback()
      },
      trigger: 'change'
    }
  ],
  keeper: [{ max: 50, message: '保管人长度不能超过 50', trigger: 'blur' }],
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
    itemType: record.itemType || '',
    quantity: record.quantity === null || record.quantity === undefined ? 1 : record.quantity,
    value: record.value === undefined ? null : record.value,
    status: record.status || 'IN_STOCK',
    caseId: record.caseId === undefined ? null : record.caseId,
    keeper: record.keeper || '',
    registerTime: record.registerTime || '',
    deptId: record.deptId === undefined ? null : record.deptId,
    deptName: record.deptName || '',
    remark: record.remark || ''
  })
}

function openCreate() {
  dialogMode.value = 'create'
  Object.assign(form, createInitialForm(), { deptId: query.deptId || null })
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
  if (caseOptions.value.length === 0) loadCaseOptions()
}

async function openEdit(row) {
  dialogMode.value = 'edit'
  fillFormFromRecord(row)
  ensureCaseOption(row.caseId, row.caseName)
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
  dialogLoading.value = true
  try {
    const detail = await getItem(row.id)
    fillFormFromRecord(detail)
    ensureCaseOption(detail.caseId, detail.caseName)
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
    const payload = {
      name: trimText(form.name),
      itemType: form.itemType,
      quantity: Number(form.quantity),
      value: Number(form.value),
      status: form.status || 'IN_STOCK',
      // 所属案件可为空：显式传 null（后端 updateById 会忽略 null，未传/置空时保持原有实现语义）
      caseId: form.caseId === undefined ? null : form.caseId,
      keeper: trimText(form.keeper),
      remark: trimText(form.remark)
    }
    if (form.registerTime) payload.registerTime = form.registerTime
    if (form.deptId !== null && form.deptId !== undefined && form.deptId !== '') payload.deptId = form.deptId

    if (isEdit.value) {
      await updateItem(form.id, payload)
      ElMessage.success('物品修改成功')
    } else {
      await createItem(payload)
      ElMessage.success('物品新增成功')
      query.pageNum = 1
    }
    dialogVisible.value = false
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === form.id) loadDetail(form.id)
  } catch (error) {
    // 错误提示由请求拦截器统一处理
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
    detail.value = await getItem(id)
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
    await deleteItem(row.id)
    ElMessage.success('物品删除成功')
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === row.id) detailVisible.value = false
  } catch (error) {
    // 拦截器已提示
  } finally {
    deletingId.value = null
  }
}

onMounted(() => {
  loadDeptTree()
  loadCaseOptions()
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
