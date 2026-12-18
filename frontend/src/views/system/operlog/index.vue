<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="操作人" prop="operatorName">
          <el-input v-model="query.operatorName" placeholder="操作人姓名（模糊）" clearable style="width: 150px" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
            <el-option v-for="opt in LOG_STATUS_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="操作时间" prop="timeRange">
          <!-- 后端 LocalDateTime 查询参数只接受 yyyy-MM-ddTHH:mm:ss，value-format 必须用 ISO 格式 -->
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
        <el-form-item v-if="!collapsed" label="操作模块" prop="module">
          <el-input v-model="query.module" placeholder="精确匹配，如 用户管理" clearable style="width: 170px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="业务类型" prop="businessType">
          <el-select v-model="query.businessType" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="opt in BUSINESS_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
      </template>
    </SearchForm>

    <div class="table-card">
      <TableToolbar v-model:columns="columns" @refresh="fetchList" />

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无操作日志">
        <el-table-column v-if="showCol('module')" prop="module" label="操作模块" width="118" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.module) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('businessType')" prop="businessType" label="业务类型" width="86" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.businessType" size="small" effect="plain" type="info">
              {{ BUSINESS_TYPE_LABEL_MAP[row.businessType] || row.businessType }}
            </el-tag>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('operatorName')" prop="operatorName" label="操作人" width="96" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.operatorName) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('deptName')" prop="deptName" label="所属部门" min-width="128" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.deptName) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('requestMethod')" prop="requestMethod" label="请求方式" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.requestMethod" size="small" effect="plain" type="info">{{ row.requestMethod }}</el-tag>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('operIp')" prop="operIp" label="操作 IP" width="124" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.operIp) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="78" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="row.status === '0' ? 'success' : 'danger'">
              {{ row.status === '0' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('costTime')" prop="costTime" label="耗时" width="90" align="right">
          <template #default="{ row }">{{ formatDuration(row.costTime) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('operTime')" prop="operTime" label="操作时间" width="166">
          <template #default="{ row }">{{ formatDateTime(row.operTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="126" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <ConfirmButton
                v-has-permi="'system:operlog:delete'"
                :message="'确定删除这条操作日志吗？删除后不可恢复。'"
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

    <el-dialog v-model="detailVisible" title="操作日志详情" width="820px" append-to-body>
      <div v-if="currentLog" class="log-detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="日志 ID">{{ currentLog.id }}</el-descriptions-item>
          <el-descriptions-item label="操作模块">{{ formatEmpty(currentLog.module) }}</el-descriptions-item>
          <el-descriptions-item label="业务类型">
            <el-tag size="small" effect="plain" type="info">
              {{ BUSINESS_TYPE_LABEL_MAP[currentLog.businessType] || formatEmpty(currentLog.businessType) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="操作状态">
            <el-tag size="small" effect="plain" :type="currentLog.status === '0' ? 'success' : 'danger'">
              {{ currentLog.status === '0' ? '成功' : '失败' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="操作人">
            {{ formatEmpty(currentLog.operatorName) }}
            <span v-if="currentLog.operatorId" class="text-muted">（ID: {{ currentLog.operatorId }}）</span>
          </el-descriptions-item>
          <el-descriptions-item label="所属部门">{{ formatEmpty(currentLog.deptName) }}</el-descriptions-item>
          <el-descriptions-item label="请求方式">{{ formatEmpty(currentLog.requestMethod) }}</el-descriptions-item>
          <el-descriptions-item label="操作 IP">{{ formatEmpty(currentLog.operIp) }}</el-descriptions-item>
          <el-descriptions-item label="耗时">{{ formatDuration(currentLog.costTime) }}</el-descriptions-item>
          <el-descriptions-item label="操作时间">{{ formatDateTime(currentLog.operTime) }}</el-descriptions-item>
          <el-descriptions-item label="调用方法" :span="2">
            <span class="code-text method-text">{{ formatEmpty(currentLog.method) }}</span>
          </el-descriptions-item>
          <el-descriptions-item v-if="currentLog.errorMsg" label="错误信息" :span="2">
            <div class="log-error">{{ currentLog.errorMsg }}</div>
          </el-descriptions-item>
          <el-descriptions-item label="请求参数" :span="2">
            <pre class="log-pre">{{ formatJson(currentLog.operParam) }}</pre>
          </el-descriptions-item>
          <el-descriptions-item label="返回结果" :span="2">
            <pre class="log-pre">{{ formatJson(currentLog.jsonResult) }}</pre>
          </el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 操作日志：对接 GET /system/operlogs（分页查询）与 DELETE /system/operlogs/{id}。
// 后端 OperLogQuery 字段：pageNum,pageSize,module（精确）,businessType,operatorName（模糊）,status,beginTime,endTime。
// 关键点：beginTime/endTime 为 LocalDateTime，实测只接受 yyyy-MM-ddTHH:mm:ss（带空格的格式会 400），
// 所以日期选择器 value-format 固定为 YYYY-MM-DDTHH:mm:ss，直接作为查询参数提交。
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import { listOperLogs, deleteOperLog } from '@/api/system/operlog'
import {
  BUSINESS_TYPE_OPTIONS,
  BUSINESS_TYPE_LABEL_MAP,
  LOG_STATUS_OPTIONS
} from '@/utils/constants'
import { formatDateTime, formatDuration, formatEmpty, formatJson } from '@/utils/format'

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  operatorName: '',
  module: '',
  businessType: '',
  status: '',
  timeRange: []
})

// 仅取时间部分：开始默认 00:00:00，结束默认 23:59:59
const defaultTime = [new Date(2000, 1, 1, 0, 0, 0), new Date(2000, 1, 1, 23, 59, 59)]

const list = ref([])
const total = ref(0)
const loading = ref(false)
const columns = ref([
  { prop: 'module', label: '操作模块' },
  { prop: 'businessType', label: '业务类型' },
  { prop: 'operatorName', label: '操作人' },
  { prop: 'deptName', label: '所属部门', visible: false },
  { prop: 'requestMethod', label: '请求方式', visible: false },
  { prop: 'operIp', label: '操作 IP' },
  { prop: 'status', label: '状态' },
  { prop: 'costTime', label: '耗时' },
  { prop: 'operTime', label: '操作时间' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

async function fetchList() {
  loading.value = true
  try {
    const range = Array.isArray(query.timeRange) ? query.timeRange : []
    const data = await listOperLogs({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      operatorName: query.operatorName,
      module: query.module,
      businessType: query.businessType,
      status: query.status,
      beginTime: range[0] || undefined,
      endTime: range[1] || undefined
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
  query.operatorName = ''
  query.module = ''
  query.businessType = ''
  query.status = ''
  query.timeRange = []
  query.pageNum = 1
  fetchList()
}

// ---------- 详情 ----------
const detailVisible = ref(false)
const currentLog = ref(null)

function openDetail(row) {
  currentLog.value = row
  detailVisible.value = true
}

// ---------- 删除 ----------
const deletingId = ref(null)

async function handleDelete(row) {
  deletingId.value = row.id
  try {
    await deleteOperLog(row.id)
    ElMessage.success('操作日志删除成功')
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
  } catch (error) {
    // 拦截器已提示
  } finally {
    deletingId.value = null
  }
}

onMounted(fetchList)
</script>

<style scoped>
.log-detail :deep(.el-descriptions__label) {
  width: 96px;
  font-weight: 500;
  color: #526176;
  white-space: nowrap;
}

.method-text {
  word-break: break-all;
  white-space: normal;
}

.log-error {
  padding: 8px 10px;
  font-size: 12.5px;
  line-height: 1.6;
  color: #b91c1c;
  word-break: break-all;
  background: #fef2f2;
  border: 1px solid #fecaca;
  border-radius: 6px;
}

.log-pre {
  max-height: 180px;
  padding: 10px 12px;
  margin: 0;
  overflow: auto;
  font-family: Consolas, Monaco, 'Courier New', monospace;
  font-size: 12px;
  line-height: 1.6;
  color: #334155;
  word-break: break-all;
  white-space: pre-wrap;
  background: #f6f8fb;
  border: 1px solid #e9eef6;
  border-radius: 6px;
}
</style>
