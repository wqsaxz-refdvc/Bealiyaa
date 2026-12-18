<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="数据类型" prop="dataType">
          <DictSelect v-model="query.dataType" type="SHARE_DATA_TYPE" placeholder="全部" style="width: 150px" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <DictSelect v-model="query.status" type="SHARE_STATUS" placeholder="全部" style="width: 140px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="申请部门" prop="fromDeptId">
          <el-input v-model="query.fromDeptId" placeholder="按申请部门名称筛选（当前页）" clearable style="width: 200px" />
        </el-form-item>
      </template>
    </SearchForm>

    <div class="table-card">
      <TableToolbar v-model:columns="columns" :refreshing="loading" @refresh="fetchList">
        <span class="toolbar-tip text-muted">
          待我审批列表（当前登录人所在部门收到的共享申请）；申请人不能审批自己发起的申请。
        </span>
      </TableToolbar>

      <el-table v-loading="loading" :data="displayList" row-key="id" border stripe empty-text="暂无共享审批记录">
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
        <el-table-column v-if="showCol('reason')" prop="reason" label="共享事由" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.reason) }}</template>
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
        <el-table-column label="操作" width="132" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="row.status === 'PENDING'"
                v-has-permi="'share:approve:handle'"
                link
                type="primary"
                @click="openApprove(row)"
              >审批</el-button>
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

    <!-- 详情：审批信息 + 数据快照 -->
    <el-dialog v-model="detailVisible" title="共享申请详情" width="880px" append-to-body>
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

    <!-- 审批弹窗 -->
    <el-dialog v-model="approveVisible" title="审批共享申请" width="560px" append-to-body :close-on-click-modal="false">
      <el-descriptions v-if="current" :column="2" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="共享单号">
          <span class="code-text">{{ current.code }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="数据类型">
          <DictTag type="SHARE_DATA_TYPE" :value="current.dataType" />
        </el-descriptions-item>
        <el-descriptions-item label="申请部门">{{ formatEmpty(current.fromDeptName) }}</el-descriptions-item>
        <el-descriptions-item label="申请人">{{ formatEmpty(current.applyUserName) }}</el-descriptions-item>
        <el-descriptions-item label="数据条数">{{ formatEmpty(current.dataCount) }}</el-descriptions-item>
        <el-descriptions-item label="过期时间">{{ formatDateTime(current.expireTime) }}</el-descriptions-item>
        <el-descriptions-item label="共享事由" :span="2">{{ formatEmpty(current.reason) }}</el-descriptions-item>
      </el-descriptions>

      <el-form ref="approveFormRef" :model="approveForm" :rules="approveRules" label-width="92px">
        <el-form-item label="审批结果" prop="approved">
          <el-radio-group v-model="approveForm.approved">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">拒绝</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审批意见" prop="note">
          <el-input
            v-model="approveForm.note"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请填写审批意见（必填）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="approveVisible = false">取消</el-button>
        <el-button type="primary" :loading="approveLoading" @click="submitApprove">提交审批</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 共享审批：查询所在部门收到的共享申请（direction=APPROVE），支持通过 / 拒绝与查看数据快照。
// 对接接口：GET /shares?direction=APPROVE、GET /shares/{id}、GET /shares/{id}/data、PUT /shares/{id}/approve。
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import DictSelect from '@/components/DictSelect.vue'
import DictTag from '@/components/DictTag.vue'
import { listShares, getShare, approveShare, getShareData } from '@/api/biz/share'
import { useUserStore } from '@/stores/user'
import { formatDateTime, formatEmpty, formatMoney } from '@/utils/format'

const userStore = useUserStore()

// 默认展示待审批（PENDING），可切换为全部或其他状态查看历史审批记录
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  dataType: '',
  status: 'PENDING',
  fromDeptId: ''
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
  { prop: 'reason', label: '共享事由', visible: false },
  { prop: 'applyUserName', label: '申请人' },
  { prop: 'applyTime', label: '申请时间' },
  { prop: 'expireTime', label: '过期时间', visible: false }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

// 申请部门名称按当前页前端过滤（后端 ShareQuery 未提供部门/单号条件）
const displayList = computed(() => {
  const keyword = (query.fromDeptId || '').trim()
  if (!keyword) return list.value
  return list.value.filter((row) => String(row.fromDeptName || '').includes(keyword))
})

async function fetchList() {
  loading.value = true
  try {
    const data = await listShares({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      direction: 'APPROVE',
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
  query.dataType = ''
  query.status = 'PENDING'
  query.fromDeptId = ''
  query.pageNum = 1
  fetchList()
}

// ---------- 详情与快照 ----------
const detailVisible = ref(false)
const current = ref(null)
const snapshot = ref([])
const snapshotLoading = ref(false)

function canViewData(row) {
  return !!row && (row.status === 'APPROVED' || row.status === 'RECEIVED')
}

function openDetail(row) {
  current.value = row
  snapshot.value = []
  detailVisible.value = true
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
    snapshot.value = []
  } finally {
    snapshotLoading.value = false
  }
}

// ---------- 审批 ----------
const approveVisible = ref(false)
const approveFormRef = ref(null)
const approveLoading = ref(false)
const approveForm = reactive({
  approved: true,
  note: ''
})

const approveRules = {
  approved: [{ required: true, message: '请选择审批结果', trigger: 'change' }],
  note: [
    { required: true, message: '请填写审批意见', trigger: 'blur' },
    { max: 500, message: '审批意见长度不能超过 500', trigger: 'blur' }
  ]
}

function openApprove(row) {
  current.value = row
  approveForm.approved = true
  approveForm.note = ''
  approveVisible.value = true
  nextTick(() => {
    if (approveFormRef.value) approveFormRef.value.clearValidate()
  })
}

async function submitApprove() {
  if (!current.value || !approveFormRef.value) return
  try {
    await approveFormRef.value.validate()
  } catch (error) {
    return
  }
  // 申请人不能审批自己的申请：前端提前给出友好提示，后端同样会返回 403
  const currentUserId = userStore.user && userStore.user.id
  if (currentUserId !== undefined && currentUserId !== null && String(current.value.applyUserId) === String(currentUserId)) {
    ElMessage.warning('申请人不能审批自己发起的共享申请，请由其他审批人处理')
    return
  }
  approveLoading.value = true
  try {
    await approveShare(current.value.id, {
      approved: approveForm.approved,
      note: approveForm.note.trim()
    })
    ElMessage.success(approveForm.approved ? '已通过该共享申请' : '已拒绝该共享申请')
    approveVisible.value = false
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
  } catch (error) {
    // 403（如申请人审批自己的申请、非接收部门）、状态已变化、资源不存在等由拦截器展示后端提示
  } finally {
    approveLoading.value = false
  }
}

onMounted(fetchList)
</script>

<style scoped>
.toolbar-tip {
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
</style>
