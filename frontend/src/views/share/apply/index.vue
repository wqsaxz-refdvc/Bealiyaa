<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="共享单号" prop="code">
          <el-input v-model="query.code" placeholder="当前页按单号筛选" clearable style="width: 170px" />
        </el-form-item>
        <el-form-item label="数据类型" prop="dataType">
          <DictSelect v-model="query.dataType" type="SHARE_DATA_TYPE" placeholder="全部" style="width: 150px" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <DictSelect v-model="query.status" type="SHARE_STATUS" placeholder="全部" style="width: 140px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="申请时间" prop="timeRange">
          <!-- 后端 LocalDateTime 查询参数只接受 ISO 格式，展示格式仍用 YYYY-MM-DD HH:mm:ss -->
          <el-date-picker
            v-model="query.timeRange"
            type="datetimerange"
            value-format="YYYY-MM-DDTHH:mm:ss"
            format="YYYY-MM-DD HH:mm:ss"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            :default-time="defaultTime"
            unlink-panels
            style="width: 340px"
          />
        </el-form-item>
      </template>
    </SearchForm>

    <div class="table-card">
      <TableToolbar
        v-model:columns="columns"
        show-add
        add-text="发起共享"
        add-permi="share:apply:add"
        :refreshing="loading"
        @add="openApply"
        @refresh="fetchList"
      >
        <el-radio-group v-model="direction" @change="handleDirectionChange">
          <el-radio-button value="APPLY">我发起的</el-radio-button>
          <el-radio-button value="APPROVE">发给我的</el-radio-button>
        </el-radio-group>
      </TableToolbar>

      <div class="filter-tip text-muted">
        后端列表接口支持「方向 / 数据类型 / 状态」服务端筛选；单号、申请时间为当前页数据的前端筛选。
      </div>

      <el-table v-loading="loading" :data="displayList" row-key="id" border stripe empty-text="暂无共享记录">
        <el-table-column v-if="showCol('code')" prop="code" label="共享单号" width="150" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('dataType')" prop="dataType" label="数据类型" width="104" align="center">
          <template #default="{ row }"><DictTag type="SHARE_DATA_TYPE" :value="row.dataType" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('fromDeptName')" prop="fromDeptName" label="申请部门" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.fromDeptName) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('toDeptName')" prop="toDeptName" label="接收部门" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.toDeptName) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('dataCount')" prop="dataCount" label="数据条数" width="88" align="center">
          <template #default="{ row }">{{ formatEmpty(row.dataCount) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="92" align="center">
          <template #default="{ row }"><DictTag type="SHARE_STATUS" :value="row.status" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('applyUserName')" prop="applyUserName" label="申请人" width="96" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.applyUserName) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('applyTime')" prop="applyTime" label="申请时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('expireTime')" prop="expireTime" label="过期时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.expireTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="128" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <ConfirmButton
                v-if="direction === 'APPROVE' && row.status === 'APPROVED'"
                v-has-permi="'share:apply:query'"
                button-type="primary"
                :message="'确认接收共享「' + row.code + '」的数据吗？接收后状态将变为已接收。'"
                :loading="receivingId === row.id"
                @confirm="handleReceive(row)"
              >接收</ConfirmButton>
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

    <!-- 详情：审批信息 + 共享数据快照（脱敏） -->
    <el-dialog v-model="detailVisible" title="共享详情" width="880px" append-to-body>
      <template v-if="current">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="共享单号">
            <span class="code-text">{{ current.code }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <DictTag type="SHARE_STATUS" :value="current.status" />
          </el-descriptions-item>
          <el-descriptions-item label="数据类型">
            <DictTag type="SHARE_DATA_TYPE" :value="current.dataType" />
          </el-descriptions-item>
          <el-descriptions-item label="数据条数">{{ formatEmpty(current.dataCount) }}</el-descriptions-item>
          <el-descriptions-item label="申请部门">{{ formatEmpty(current.fromDeptName) }}</el-descriptions-item>
          <el-descriptions-item label="接收部门">{{ formatEmpty(current.toDeptName) }}</el-descriptions-item>
          <el-descriptions-item label="申请人">{{ formatEmpty(current.applyUserName) }}</el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ formatDateTime(current.applyTime) }}</el-descriptions-item>
          <el-descriptions-item label="过期时间">{{ formatDateTime(current.expireTime) }}</el-descriptions-item>
          <el-descriptions-item label="审批人">{{ formatEmpty(current.approveUserName) }}</el-descriptions-item>
          <el-descriptions-item label="审批时间">{{ formatDateTime(current.approveTime) }}</el-descriptions-item>
          <el-descriptions-item label="审批意见">{{ formatEmpty(current.approveNote) }}</el-descriptions-item>
          <el-descriptions-item label="共享事由" :span="2">{{ formatEmpty(current.reason) }}</el-descriptions-item>
        </el-descriptions>

        <div class="snapshot-head">
          <span class="section-title">共享数据快照（脱敏）</span>
          <el-button
            v-if="canViewData(current)"
            size="small"
            :loading="snapshotLoading"
            @click="loadSnapshot(current.id)"
          >刷新快照</el-button>
        </div>

        <el-alert
          v-if="!canViewData(current)"
          type="info"
          :closable="false"
          show-icon
          title="当前状态不可查看数据快照：仅「已批准 / 已接收」且未过期的共享可查看。"
        />
        <el-table
          v-else
          v-loading="snapshotLoading"
          :data="snapshot"
          border
          size="small"
          max-height="320"
          empty-text="暂无共享数据"
        >
          <el-table-column label="ID" prop="id" width="70" />
          <el-table-column label="编号" prop="code" min-width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ formatEmpty(row.code) }}</template>
          </el-table-column>
          <el-table-column label="名称 / 标题" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ formatEmpty(row.name || row.title) }}</template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'ALARM'" label="警情类型" width="96" align="center">
            <template #default="{ row }"><DictTag type="ALARM_TYPE" :value="row.type" /></template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'ALARM'" label="警情状态" width="96" align="center">
            <template #default="{ row }"><DictTag type="ALARM_STATUS" :value="row.status" /></template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'ALARM'" label="警情时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.time) }}</template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'CASE'" label="案件类型" width="96" align="center">
            <template #default="{ row }"><DictTag type="CASE_TYPE" :value="row.type" /></template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'CASE'" label="案件状态" width="96" align="center">
            <template #default="{ row }"><DictTag type="CASE_STATUS" :value="row.status" /></template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'PLACE'" label="场所类别" width="96" align="center">
            <template #default="{ row }"><DictTag type="PLACE_TYPE" :value="row.type" /></template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'PLACE'" label="风险等级" width="96" align="center">
            <template #default="{ row }"><DictTag type="RISK_LEVEL" :value="row.riskLevel" /></template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'ITEM'" label="物品类别" width="96" align="center">
            <template #default="{ row }"><DictTag type="ITEM_TYPE" :value="row.type" /></template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'ITEM'" label="数量" width="80" align="center">
            <template #default="{ row }">{{ formatEmpty(row.quantity) }}</template>
          </el-table-column>
          <el-table-column v-if="current.dataType === 'ITEM'" label="价值" width="110" align="right">
            <template #default="{ row }">{{ formatMoney(row.value) }}</template>
          </el-table-column>
          <el-table-column label="备注" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">{{ formatEmpty(row.remark) }}</template>
          </el-table-column>
        </el-table>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 发起共享 -->
    <el-dialog v-model="applyVisible" title="发起共享申请" width="760px" append-to-body :close-on-click-modal="false">
      <el-form ref="applyFormRef" :model="applyForm" :rules="applyRules" label-width="104px">
        <el-form-item label="接收部门" prop="toDeptId">
          <el-select
            v-if="!deptOptionsFailed"
            v-model="applyForm.toDeptId"
            placeholder="请选择接收部门（仅显示可共享部门）"
            filterable
            style="width: 100%"
          >
            <el-option v-for="dept in deptOptions" :key="dept.id" :label="dept.name" :value="dept.id" />
          </el-select>
          <el-input-number v-else v-model="applyForm.toDeptId" :min="1" :controls="false" placeholder="请输入接收部门 ID" style="width: 220px" />
          <div class="form-tip">
            仅可选择已开启跨部门共享（shareable=1）的部门，且不能向本部门共享。部门列表加载失败时可手动输入部门 ID。
          </div>
        </el-form-item>
        <el-form-item label="数据类型" prop="dataType">
          <DictSelect
            v-model="applyForm.dataType"
            type="SHARE_DATA_TYPE"
            :clearable="false"
            placeholder="请选择共享数据类型"
            style="width: 240px"
            @change="handleDataTypeChange"
          />
        </el-form-item>
        <el-form-item label="共享数据" prop="dataIds">
          <div class="candidate-wrap">
            <el-alert
              v-if="!applyForm.dataType"
              type="info"
              :closable="false"
              show-icon
              title="请先选择数据类型，再勾选需要共享的数据。"
            />
            <template v-else>
              <el-table
                ref="candidateTableRef"
                v-loading="candidateLoading"
                :data="candidateList"
                row-key="id"
                border
                size="small"
                max-height="220"
                :empty-text="candidateFailed ? '候选数据加载失败，请手动输入数据 ID' : '暂无可选数据'"
                @selection-change="handleSelectionChange"
              >
                <el-table-column type="selection" width="44" />
                <el-table-column label="ID" prop="id" width="76" />
                <el-table-column label="编号" prop="code" width="150" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatEmpty(row.code) }}</template>
                </el-table-column>
                <el-table-column label="名称 / 标题" prop="name" min-width="180" show-overflow-tooltip>
                  <template #default="{ row }">{{ formatEmpty(row.name) }}</template>
                </el-table-column>
              </el-table>
              <el-alert
                v-if="candidateFailed"
                type="warning"
                :closable="false"
                show-icon
                style="margin-top: 8px"
                title="候选数据列表加载失败（可能缺少对应模块的数据查询权限），可在下方手动输入数据 ID。"
              />
              <div class="manual-ids">
                <el-input
                  v-model="manualIdsText"
                  placeholder="也可手动输入数据 ID，多个用英文逗号分隔，例如：1,2,3"
                  clearable
                />
              </div>
              <div class="form-tip">
                已选择 {{ selectedIds.length }} 条候选数据，手动补充 {{ manualIds.length }} 个 ID，合计 {{ dataIdsPreview.length }} 个数据 ID。
              </div>
            </template>
          </div>
        </el-form-item>
        <el-form-item label="共享事由" prop="reason">
          <el-input
            v-model="applyForm.reason"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请说明共享目的与使用范围"
          />
        </el-form-item>
        <el-form-item label="有效期" prop="expireHours">
          <el-input-number v-model="applyForm.expireHours" :min="1" :max="720" :step="1" />
          <span class="unit-tip">小时（1~720，默认 24 小时）</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applyLoading" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 共享申请：我发起的 / 发给我的两个方向切换。
// 对接接口：GET /shares、GET /shares/{id}、GET /shares/{id}/data、POST /shares、PUT /shares/{id}/receive。
// 后端 ShareQuery 只支持 direction / status / dataType 三个筛选字段，单号与申请时间仅做当前页前端筛选并在页面明确提示。
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import DictSelect from '@/components/DictSelect.vue'
import DictTag from '@/components/DictTag.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import {
  listShares,
  getShare,
  createShare,
  receiveShare,
  getShareData,
  listAlarmOptionsForShare,
  listPlaceAllForShare,
  listCaseCandidates,
  listPersonCandidates,
  listItemCandidates
} from '@/api/biz/share'
import { listAllDepts } from '@/api/system/dept'
import { useUserStore } from '@/stores/user'
import { formatDateTime, formatEmpty, formatMoney } from '@/utils/format'

const userStore = useUserStore()
const defaultTime = [new Date(2000, 1, 1, 0, 0, 0), new Date(2000, 1, 1, 23, 59, 59)]

const direction = ref('APPLY')
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  code: '',
  dataType: '',
  status: '',
  timeRange: []
})

const list = ref([])
const total = ref(0)
const loading = ref(false)
const columns = ref([
  { prop: 'code', label: '共享单号' },
  { prop: 'dataType', label: '数据类型' },
  { prop: 'fromDeptName', label: '申请部门' },
  { prop: 'toDeptName', label: '接收部门' },
  { prop: 'dataCount', label: '数据条数' },
  { prop: 'status', label: '状态' },
  { prop: 'applyUserName', label: '申请人', visible: false },
  { prop: 'applyTime', label: '申请时间' },
  { prop: 'expireTime', label: '过期时间' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

// 单号与申请时间只对当前页数据做前端过滤（后端 ShareQuery 无对应字段，避免传了被忽略造成误解）
const displayList = computed(() => {
  const keyword = (query.code || '').trim().toLowerCase()
  const range = Array.isArray(query.timeRange) ? query.timeRange : []
  return list.value.filter((row) => {
    if (keyword && !String(row.code || '').toLowerCase().includes(keyword)) return false
    if (range.length === 2 && range[0] && range[1]) {
      const time = dayjs(row.applyTime)
      if (!time.isValid() || time.isBefore(dayjs(range[0])) || time.isAfter(dayjs(range[1]))) return false
    }
    return true
  })
})

async function fetchList() {
  loading.value = true
  try {
    const data = await listShares({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      direction: direction.value,
      dataType: query.dataType,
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
  query.code = ''
  query.dataType = ''
  query.status = ''
  query.timeRange = []
  query.pageNum = 1
  fetchList()
}

function handleDirectionChange() {
  query.pageNum = 1
  fetchList()
}

// ---------- 详情与数据快照 ----------
const detailVisible = ref(false)
const current = ref(null)
const snapshot = ref([])
const snapshotLoading = ref(false)

// 展示状态 EXPIRED 已在后端按过期时间换算；只有 APPROVED / RECEIVED 才允许查看快照
function canViewData(row) {
  return !!row && (row.status === 'APPROVED' || row.status === 'RECEIVED')
}

function openDetail(row) {
  current.value = row
  snapshot.value = []
  detailVisible.value = true
  // 刷新一次详情，避免列表数据过期；失败时静默沿用列表行数据
  getShare(row.id, { silentError: true })
    .then((data) => {
      if (data && current.value && current.value.id === row.id) current.value = data
      if (canViewData(current.value)) loadSnapshot(row.id)
    })
    .catch(() => {
      if (canViewData(current.value)) loadSnapshot(row.id)
    })
}

async function loadSnapshot(id) {
  snapshotLoading.value = true
  try {
    const data = await getShareData(id)
    snapshot.value = Array.isArray(data) ? data : []
  } catch (error) {
    // 状态非法 / 已过期 / 无权访问等由请求拦截器展示后端友好提示
    snapshot.value = []
  } finally {
    snapshotLoading.value = false
  }
}

// ---------- 接收 ----------
const receivingId = ref(null)

async function handleReceive(row) {
  receivingId.value = row.id
  try {
    await receiveShare(row.id)
    ElMessage.success('已确认接收共享数据')
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
  } catch (error) {
    // 拦截器已提示（如状态已变化、非接收部门等）
  } finally {
    receivingId.value = null
  }
}

// ---------- 发起共享 ----------
const applyVisible = ref(false)
const applyFormRef = ref(null)
const applyLoading = ref(false)
const candidateTableRef = ref(null)
const applyForm = reactive({
  toDeptId: undefined,
  dataType: '',
  reason: '',
  expireHours: 24
})

const applyRules = {
  toDeptId: [{ required: true, message: '请选择接收部门', trigger: ['blur', 'change'] }],
  dataType: [{ required: true, message: '请选择数据类型', trigger: 'change' }],
  expireHours: [{ required: true, message: '请输入有效期小时数', trigger: ['blur', 'change'] }],
  reason: [{ max: 500, message: '共享事由长度不能超过 500', trigger: 'blur' }]
}

// 部门下拉：仅保留启用且开启共享的部门，并排除本部门（后端也会校验，这里提前过滤减少无效提交）
const deptOptions = ref([])
const deptOptionsFailed = ref(false)

async function loadDeptOptions() {
  try {
    const data = await listAllDepts({ silentError: true })
    const ownDeptId = userStore.user && userStore.user.deptId
    deptOptions.value = (Array.isArray(data) ? data : []).filter(
      (dept) => String(dept.status) === '0' && Number(dept.shareable) === 1 && String(dept.id) !== String(ownDeptId)
    )
    deptOptionsFailed.value = false
  } catch (error) {
    // 无 system:dept:query 权限时降级为手动输入部门 ID
    deptOptions.value = []
    deptOptionsFailed.value = true
  }
}

// 候选数据：按数据类型从对应业务模块的只读列表接口加载；失败时允许手动输入数据 ID
const candidateList = ref([])
const candidateLoading = ref(false)
const candidateFailed = ref(false)
const selectedIds = ref([])
const manualIdsText = ref('')

const manualIds = computed(() => {
  const text = String(manualIdsText.value || '').trim()
  if (!text) return []
  return Array.from(
    new Set(
      text
        .split(/[,，\s]+/)
        .map((item) => Number(item.trim()))
        .filter((num) => Number.isInteger(num) && num > 0)
    )
  )
})

const dataIdsPreview = computed(() => Array.from(new Set([...selectedIds.value, ...manualIds.value])))

function handleSelectionChange(rows) {
  selectedIds.value = (rows || []).map((row) => Number(row.id)).filter((id) => Number.isInteger(id) && id > 0)
}

function toCandidate(item) {
  return {
    id: item.id,
    code: item.code || '',
    name: item.name || item.title || ''
  }
}

async function loadCandidates(dataType) {
  candidateList.value = []
  selectedIds.value = []
  candidateFailed.value = false
  if (!dataType) return
  candidateLoading.value = true
  try {
    let rows = []
    if (dataType === 'ALARM') {
      rows = await listAlarmOptionsForShare({ silentError: true })
      candidateList.value = (Array.isArray(rows) ? rows : []).map(toCandidate)
    } else if (dataType === 'PLACE') {
      rows = await listPlaceAllForShare({ silentError: true })
      candidateList.value = (Array.isArray(rows) ? rows : []).map(toCandidate)
    } else if (dataType === 'CASE') {
      rows = await listCaseCandidates({ pageNum: 1, pageSize: 100 }, { silentError: true })
      candidateList.value = ((rows && rows.records) || []).map(toCandidate)
    } else if (dataType === 'PERSON') {
      rows = await listPersonCandidates({ pageNum: 1, pageSize: 100 }, { silentError: true })
      candidateList.value = ((rows && rows.records) || []).map(toCandidate)
    } else if (dataType === 'ITEM') {
      rows = await listItemCandidates({ pageNum: 1, pageSize: 100 }, { silentError: true })
      candidateList.value = ((rows && rows.records) || []).map(toCandidate)
    }
    if (!candidateList.value.length) candidateFailed.value = false
  } catch (error) {
    candidateFailed.value = true
    candidateList.value = []
  } finally {
    candidateLoading.value = false
  }
}

function handleDataTypeChange(value) {
  selectedIds.value = []
  manualIdsText.value = ''
  if (candidateTableRef.value) candidateTableRef.value.clearSelection()
  loadCandidates(value)
}

function openApply() {
  applyForm.toDeptId = undefined
  applyForm.dataType = ''
  applyForm.reason = ''
  applyForm.expireHours = 24
  candidateList.value = []
  selectedIds.value = []
  manualIdsText.value = ''
  candidateFailed.value = false
  applyVisible.value = true
  loadDeptOptions()
  nextTick(() => {
    if (applyFormRef.value) applyFormRef.value.clearValidate()
    if (candidateTableRef.value) candidateTableRef.value.clearSelection()
  })
}

async function submitApply() {
  if (!applyFormRef.value) return
  try {
    await applyFormRef.value.validate()
  } catch (error) {
    return
  }
  const dataIds = dataIdsPreview.value
  if (dataIds.length === 0) {
    ElMessage.warning('请勾选候选数据或手动输入至少一个数据 ID')
    return
  }
  applyLoading.value = true
  try {
    await createShare({
      toDeptId: applyForm.toDeptId,
      dataType: applyForm.dataType,
      dataIds,
      reason: applyForm.reason ? applyForm.reason.trim() : undefined,
      expireHours: applyForm.expireHours
    })
    ElMessage.success('共享申请已提交，等待接收部门审批')
    applyVisible.value = false
    direction.value = 'APPLY'
    query.pageNum = 1
    fetchList()
  } catch (error) {
    // 防重复提交、数据范围校验、部门不可共享等错误由拦截器展示后端提示
  } finally {
    applyLoading.value = false
  }
}

onMounted(fetchList)
</script>

<style scoped>
.filter-tip {
  margin: -4px 0 10px;
  font-size: 12px;
  line-height: 1.6;
}

.snapshot-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 16px 0 8px;
}

.section-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
}

.candidate-wrap {
  width: 100%;
}

.manual-ids {
  margin-top: 8px;
}

.unit-tip {
  margin-left: 10px;
  font-size: 12.5px;
  color: #8a97a8;
}
</style>
