<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="预警单号" prop="code">
          <el-input v-model="query.code" placeholder="请输入预警单号" clearable style="width: 190px" />
        </el-form-item>
        <el-form-item label="级别" prop="level">
          <DictSelect v-model="query.level" type="WARN_LEVEL" placeholder="全部" style="width: 130px" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <DictSelect v-model="query.status" type="WARN_STATUS" placeholder="全部" style="width: 140px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="生成时间" prop="timeRange">
          <el-date-picker
            v-model="query.timeRange"
            type="datetimerange"
            value-format="YYYY-MM-DDTHH:mm:ss"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            style="width: 350px"
          />
        </el-form-item>
      </template>
    </SearchForm>

    <div class="table-card">
      <TableToolbar v-model:columns="columns" :refreshing="loading" @refresh="fetchList">
        <el-button v-has-permi="'warning:rule:toggle'" :loading="scanning" @click="handleScan">手动扫描</el-button>
        <el-tag size="small" :type="streamTagType" effect="light">{{ streamText }}</el-tag>
        <span class="toolbar-tip text-muted">
          处置闭环：待派发 → 已派发 → 处理中 → 待复核 → 已解决 → 已关闭（复核退回回到处理中）
        </span>
      </TableToolbar>

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无预警记录">
        <el-table-column v-if="showCol('code')" prop="code" label="预警单号" width="160" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('title')" prop="title" label="预警标题" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.title) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('ruleName')" prop="ruleName" label="命中规则" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.ruleName) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('level')" prop="level" label="级别" width="90" align="center">
          <template #default="{ row }"><DictTag type="WARN_LEVEL" :value="row.level" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="100" align="center">
          <template #default="{ row }"><DictTag type="WARN_STATUS" :value="row.status" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('deptName')" prop="deptName" label="责任部门" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.deptName) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('assigneeName')" prop="assigneeName" label="承办人" width="100" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.assigneeName) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('createTime')" prop="createTime" label="生成时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button v-if="row.status === 'PENDING'" v-has-permi="'warning:record:assign'" link type="primary" @click="openAction(row, 'assign')">派发</el-button>
              <el-button v-else-if="row.status === 'ASSIGNED'" v-has-permi="'warning:record:handle'" link type="primary" @click="openAction(row, 'handle')">接单</el-button>
              <el-button v-else-if="row.status === 'PROCESSING'" v-has-permi="'warning:record:handle'" link type="primary" @click="openAction(row, 'submit')">提交复核</el-button>
              <el-button v-else-if="row.status === 'REVIEWING'" v-has-permi="'warning:record:review'" link type="primary" @click="openAction(row, 'review')">复核</el-button>
              <el-button v-else-if="row.status === 'RESOLVED'" v-has-permi="'warning:record:close'" link type="primary" @click="openAction(row, 'close')">关闭</el-button>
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

    <!-- 详情：基础信息 + 触发数据 + 处置流水 -->
    <el-dialog v-model="detailVisible" title="预警详情" width="900px" append-to-body>
      <template v-if="current">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="预警单号"><span class="code-text">{{ current.code }}</span></el-descriptions-item>
          <el-descriptions-item label="当前状态"><DictTag type="WARN_STATUS" :value="current.status" /></el-descriptions-item>
          <el-descriptions-item label="预警标题" :span="2">{{ formatEmpty(current.title) }}</el-descriptions-item>
          <el-descriptions-item label="命中规则">{{ formatEmpty(current.ruleName) }}（{{ formatEmpty(current.ruleCode) }}）</el-descriptions-item>
          <el-descriptions-item label="级别"><DictTag type="WARN_LEVEL" :value="current.level" /></el-descriptions-item>
          <el-descriptions-item label="责任部门">{{ formatEmpty(current.deptName) }}</el-descriptions-item>
          <el-descriptions-item label="承办人">{{ formatEmpty(current.assigneeName) }}</el-descriptions-item>
          <el-descriptions-item label="处理人">{{ formatEmpty(current.handleUserName) }}</el-descriptions-item>
          <el-descriptions-item label="处理时间">{{ formatDateTime(current.handleTime) }}</el-descriptions-item>
          <el-descriptions-item label="解决时间">{{ formatDateTime(current.resolveTime) }}</el-descriptions-item>
          <el-descriptions-item label="生成时间">{{ formatDateTime(current.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="去重键">{{ formatEmpty(current.dedupKey) }}</el-descriptions-item>
          <el-descriptions-item label="关联警情 / 场所 / 人员">
            {{ formatEmpty(current.relatedAlarmId) }} / {{ formatEmpty(current.relatedPlaceId) }} / {{ formatEmpty(current.relatedPersonId) }}
          </el-descriptions-item>
          <el-descriptions-item label="处理说明" :span="2">{{ formatEmpty(current.handleNote) }}</el-descriptions-item>
          <el-descriptions-item label="预警内容" :span="2">{{ formatEmpty(current.content) }}</el-descriptions-item>
        </el-descriptions>

        <div class="section-head"><span class="section-title">触发数据（规则命中时的统计快照）</span></div>
        <pre class="payload-box">{{ formatJson(current.payload) }}</pre>

        <div class="section-head"><span class="section-title">处置流水</span></div>
        <el-timeline v-if="current.handleLogs && current.handleLogs.length">
          <el-timeline-item
            v-for="log in current.handleLogs"
            :key="log.id"
            :timestamp="formatDateTime(log.createTime)"
            placement="top"
          >
            <div class="log-line">
              <strong>{{ actionLabel(log.action) }}</strong>
              <span class="text-muted">{{ formatEmpty(log.fromStatus) }} → {{ formatEmpty(log.toStatus) }}</span>
              <span class="text-muted">操作人：{{ formatEmpty(log.userName) }}</span>
            </div>
            <div v-if="log.note" class="log-note">{{ log.note }}</div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无处置流水" :image-size="60" />
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 处置动作弹窗：派发 / 接单 / 提交复核 / 复核 / 关闭 -->
    <el-dialog v-model="actionVisible" :title="actionTitle" width="520px" append-to-body :close-on-click-modal="false">
      <el-alert
        v-if="actionMode === 'review'"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
        title="复核通过进入「已解决」，退回则回到「处理中」由承办人补充处置；复核人不能是承办人本人。"
      />
      <el-alert
        v-if="assigneeHint"
        type="warning"
        :closable="false"
        show-icon
        style="margin-bottom: 12px"
        :title="assigneeHint"
      />
      <el-form ref="actionFormRef" :model="actionForm" :rules="actionRules" label-width="92px">
        <el-form-item v-if="actionMode === 'assign'" label="承办人" prop="assigneeId">
          <el-select v-model="actionForm.assigneeId" filterable placeholder="请选择承办人（须属于责任部门）" style="width: 100%">
            <el-option v-for="opt in assigneeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="actionMode === 'review'" label="复核结果" prop="approved">
          <el-radio-group v-model="actionForm.approved">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">退回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="处理说明" prop="note">
          <el-input
            v-model="actionForm.note"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="选填：记录处置过程与结论"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="actionVisible = false">取消</el-button>
        <el-button type="primary" :loading="actionLoading" @click="submitAction">提交</el-button>
      </template>
    </el-dialog>

    <!-- 手动扫描结果：按规则给出成功 / 失败 / 跳过数量，便于定位是哪条规则出问题 -->
    <el-dialog v-model="scanVisible" title="手动扫描结果" width="520px" append-to-body>
      <el-descriptions v-if="scanResult" :column="2" border size="small">
        <el-descriptions-item label="参与规则数">{{ scanResult.totalRules }}</el-descriptions-item>
        <el-descriptions-item label="扫描成功">{{ scanResult.successRules }}</el-descriptions-item>
        <el-descriptions-item label="扫描失败">{{ scanResult.failedRules }}</el-descriptions-item>
        <el-descriptions-item label="跳过（其他实例持锁）">{{ scanResult.skippedRules }}</el-descriptions-item>
        <el-descriptions-item label="新增预警" :span="2">{{ scanResult.createdWarnings }}</el-descriptions-item>
        <el-descriptions-item
          v-if="scanResult.failedRuleCodes && scanResult.failedRuleCodes.length"
          label="失败规则"
          :span="2"
        >
          {{ scanResult.failedRuleCodes.join('、') }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button type="primary" @click="scanVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 预警记录：列表 + 详情（触发数据与处置流水）+ 六态处置闭环 + SSE 实时推送。
// 状态机与后端保持一致：PENDING → ASSIGNED → PROCESSING → REVIEWING → RESOLVED → CLOSED，
// 复核退回时 REVIEWING → PROCESSING。操作按钮只在对应状态渲染，
// 这样普通用户不会点出「当前状态不允许」的错误，权限标识再由 v-has-permi 二次过滤。
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElNotification } from 'element-plus'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import DictSelect from '@/components/DictSelect.vue'
import DictTag from '@/components/DictTag.vue'
import {
  listWarnRecords,
  getWarnRecord,
  assignWarnRecord,
  handleWarnRecord,
  submitWarnReview,
  reviewWarnRecord,
  closeWarnRecord,
  scanWarnings,
  buildWarningStreamUrl
} from '@/api/biz/warning'
import { listUsers, getUserOptions } from '@/api/system/user'
import { getToken } from '@/utils/auth'
import { formatDateTime, formatEmpty, formatJson } from '@/utils/format'

const ACTION_LABELS = {
  CREATE: '生成预警',
  ASSIGN: '派发',
  HANDLE: '接单处理',
  SUBMIT_REVIEW: '提交复核',
  REVIEW_PASS: '复核通过',
  REVIEW_REJECT: '复核退回',
  CLOSE: '关闭'
}

const ACTION_TITLES = {
  assign: '派发预警',
  handle: '接单处理',
  submit: '提交复核',
  review: '复核预警',
  close: '关闭预警'
}

function actionLabel(action) {
  return ACTION_LABELS[action] || action || '-'
}

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  code: '',
  level: '',
  status: '',
  timeRange: null
})

const list = ref([])
const total = ref(0)
const loading = ref(false)
const columns = ref([
  { prop: 'code', label: '预警单号' },
  { prop: 'title', label: '预警标题' },
  { prop: 'ruleName', label: '命中规则' },
  { prop: 'level', label: '级别' },
  { prop: 'status', label: '状态' },
  { prop: 'deptName', label: '责任部门' },
  { prop: 'assigneeName', label: '承办人' },
  { prop: 'createTime', label: '生成时间' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

async function fetchList() {
  loading.value = true
  try {
    const range = Array.isArray(query.timeRange) ? query.timeRange : []
    const data = await listWarnRecords({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      code: query.code,
      level: query.level,
      status: query.status,
      beginTime: range[0],
      endTime: range[1]
    })
    list.value = (data && data.records) || []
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
  query.level = ''
  query.status = ''
  query.timeRange = null
  query.pageNum = 1
  fetchList()
}

// ---------- 详情 ----------
const detailVisible = ref(false)
const current = ref(null)

async function openDetail(row) {
  current.value = row
  detailVisible.value = true
  try {
    const data = await getWarnRecord(row.id)
    if (data) current.value = data
  } catch (error) {
    // 详情失败时保留列表行数据，错误提示由请求拦截器统一给出
  }
}

// ---------- 处置动作 ----------
const actionVisible = ref(false)
const actionMode = ref('handle')
const actionFormRef = ref(null)
const actionLoading = ref(false)
const assigneeOptions = ref([])
const assigneeHint = ref('')
const actionForm = reactive({
  assigneeId: undefined,
  approved: true,
  note: ''
})

const actionTitle = computed(() => ACTION_TITLES[actionMode.value] || '处置预警')

const actionRules = computed(() => {
  const rules = {
    note: [{ max: 1000, message: '处理说明长度不能超过 1000', trigger: 'blur' }]
  }
  if (actionMode.value === 'assign') {
    rules.assigneeId = [{ required: true, message: '请选择承办人', trigger: 'change' }]
  }
  if (actionMode.value === 'review') {
    rules.approved = [{ required: true, message: '请选择复核结果', trigger: 'change' }]
  }
  return rules
})

// 承办人候选：优先按责任部门过滤（后端要求承办人必须属于责任部门）；
// 没有 system:user:query 权限时降级为全量用户选项，由后端兜底校验，避免派发弹窗直接不可用。
async function loadAssignees(record) {
  assigneeOptions.value = []
  assigneeHint.value = ''
  try {
    const data = await listUsers(
      { deptId: record.deptId, status: '0', pageNum: 1, pageSize: 200 },
      { silentError: true }
    )
    const rows = (data && data.records) || []
    // 用户列表的 deptId 是「本部门及下级」口径，而派发要求承办人与责任部门完全一致，
    // 这里必须再按 deptId 精确过滤，否则用户会选到下级部门的人、提交后才被后端拒绝。
    const sameDept = rows.filter((user) => String(user.deptId) === String(record.deptId))
    assigneeOptions.value = sameDept.map((user) => ({
      label: (user.nickName || user.username) + '（' + user.username + '）',
      value: user.id
    }))
    if (!assigneeOptions.value.length) {
      assigneeHint.value = '责任部门下没有可选的正常状态用户。'
    }
  } catch (error) {
    try {
      const all = await getUserOptions({ silentError: true })
      assigneeOptions.value = (all || []).map((opt) => ({ label: opt.label, value: opt.value }))
      assigneeHint.value = '当前账号没有用户查询权限，已列出全部用户；后端会校验承办人必须属于责任部门。'
    } catch (error2) {
      assigneeHint.value = '无法加载用户列表，请联系管理员分配「用户查询」权限。'
    }
  }
}

function openAction(row, mode) {
  current.value = row
  actionMode.value = mode
  actionForm.assigneeId = undefined
  actionForm.approved = true
  actionForm.note = ''
  assigneeHint.value = ''
  actionVisible.value = true
  nextTick(() => {
    if (actionFormRef.value) actionFormRef.value.clearValidate()
  })
  if (mode === 'assign') loadAssignees(row)
}

async function submitAction() {
  if (!current.value || !actionFormRef.value) return
  try {
    await actionFormRef.value.validate()
  } catch (error) {
    return
  }
  actionLoading.value = true
  try {
    const id = current.value.id
    const note = actionForm.note
    if (actionMode.value === 'assign') {
      await assignWarnRecord(id, { assigneeId: actionForm.assigneeId, note })
    } else if (actionMode.value === 'handle') {
      await handleWarnRecord(id, { note })
    } else if (actionMode.value === 'submit') {
      await submitWarnReview(id, { note })
    } else if (actionMode.value === 'review') {
      await reviewWarnRecord(id, { approved: actionForm.approved, note })
    } else if (actionMode.value === 'close') {
      await closeWarnRecord(id, { note })
    }
    ElMessage.success('操作成功')
    actionVisible.value = false
    fetchList()
  } catch (error) {
    // 状态已被他人流转、承办人越权等业务错误由拦截器提示；这里刷新列表让用户看到最新状态
    fetchList()
  } finally {
    actionLoading.value = false
  }
}

// ---------- 手动扫描 ----------
const scanning = ref(false)
const scanVisible = ref(false)
const scanResult = ref(null)

async function handleScan() {
  scanning.value = true
  try {
    const data = await scanWarnings()
    scanResult.value = data || null
    scanVisible.value = true
    fetchList()
  } catch (error) {
    // 限流 / 防重复提交 / 权限不足都由拦截器提示
  } finally {
    scanning.value = false
  }
}

// ---------- SSE 实时推送 ----------
// 后端限制「单账号最多 3 个连接」，所以不能依赖 EventSource 的无限自动重连：
// 出错时主动断开，按固定间隔重连，连续失败 3 次后停止并在工具栏提示，避免把连接额度占满。
const streamState = ref('connecting')
let eventSource = null
let retryTimer = null
let failCount = 0

const streamText = computed(() => {
  if (streamState.value === 'open') return '实时推送：已连接'
  if (streamState.value === 'connecting') return '实时推送：连接中'
  return '实时推送：已停止'
})

const streamTagType = computed(() => {
  if (streamState.value === 'open') return 'success'
  if (streamState.value === 'connecting') return 'info'
  return 'danger'
})

function closeStream() {
  if (retryTimer) {
    clearTimeout(retryTimer)
    retryTimer = null
  }
  if (eventSource) {
    eventSource.close()
    eventSource = null
  }
}

function connectStream() {
  if (typeof EventSource === 'undefined') {
    streamState.value = 'closed'
    return
  }
  const token = getToken()
  if (!token) {
    streamState.value = 'closed'
    return
  }
  closeStream()
  streamState.value = 'connecting'
  eventSource = new EventSource(buildWarningStreamUrl(token))
  eventSource.addEventListener('connected', () => {
    failCount = 0
    streamState.value = 'open'
  })
  eventSource.addEventListener('heartbeat', () => {
    failCount = 0
    streamState.value = 'open'
  })
  eventSource.addEventListener('warning', (event) => {
    let data = null
    try {
      data = JSON.parse(event.data)
    } catch (error) {
      data = null
    }
    ElNotification({
      title: '新预警',
      message: data && data.title ? data.title + '（' + (data.code || '') + '）' : '收到一条新预警',
      type: 'warning',
      duration: 6000
    })
    // 只有停在第一页时才自动刷新，避免用户正在翻页时被重置
    if (query.pageNum === 1) fetchList()
  })
  eventSource.onerror = () => {
    closeStream()
    failCount += 1
    if (failCount >= 3) {
      streamState.value = 'closed'
      return
    }
    streamState.value = 'connecting'
    retryTimer = setTimeout(connectStream, 20000)
  }
}

onMounted(() => {
  fetchList()
  connectStream()
})

onBeforeUnmount(() => {
  closeStream()
})
</script>

<style scoped>
.section-head {
  margin: 16px 0 8px;
}

.payload-box {
  max-height: 200px;
  padding: 10px 12px;
  margin: 0;
  overflow: auto;
  font-size: 12px;
  line-height: 1.6;
  background: #f6f8fb;
  border: 1px solid #e6ebf2;
  border-radius: 6px;
}

.log-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}

.log-note {
  margin-top: 4px;
  font-size: 12.5px;
  color: #5c6b7f;
}
</style>
