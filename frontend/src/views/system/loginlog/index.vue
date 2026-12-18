<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" :collapsible="false" @search="handleSearch" @reset="handleReset">
      <el-form-item label="登录账号" prop="username">
        <el-input v-model="query.username" placeholder="登录账号（模糊）" clearable style="width: 160px" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
          <el-option v-for="opt in LOG_STATUS_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="登录时间" prop="timeRange">
        <!-- 与操作日志一致：LocalDateTime 查询参数使用 ISO 格式 yyyy-MM-ddTHH:mm:ss -->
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
    </SearchForm>

    <div class="table-card">
      <TableToolbar v-model:columns="columns" @refresh="fetchList" />

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无登录日志">
        <el-table-column v-if="showCol('username')" prop="username" label="登录账号" min-width="120" show-overflow-tooltip />
        <el-table-column v-if="showCol('ip')" prop="ip" label="登录 IP" width="132" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.ip) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('browser')" prop="browser" label="浏览器" width="94">
          <template #default="{ row }">{{ formatEmpty(row.browser) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('os')" prop="os" label="操作系统" width="96">
          <template #default="{ row }">{{ formatEmpty(row.os) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="78" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="row.status === '0' ? 'success' : 'danger'">
              {{ row.status === '0' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('msg')" prop="msg" label="提示信息" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.msg) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('loginTime')" prop="loginTime" label="登录时间" width="166">
          <template #default="{ row }">{{ formatDateTime(row.loginTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="88" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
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

    <el-dialog v-model="detailVisible" title="登录日志详情" width="620px" append-to-body>
      <el-descriptions v-if="currentLog" :column="2" border size="small">
        <el-descriptions-item label="日志 ID">{{ currentLog.id }}</el-descriptions-item>
        <el-descriptions-item label="登录账号">{{ formatEmpty(currentLog.username) }}</el-descriptions-item>
        <el-descriptions-item label="登录状态">
          <el-tag size="small" effect="plain" :type="currentLog.status === '0' ? 'success' : 'danger'">
            {{ currentLog.status === '0' ? '成功' : '失败' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="登录 IP">{{ formatEmpty(currentLog.ip) }}</el-descriptions-item>
        <el-descriptions-item label="浏览器">{{ formatEmpty(currentLog.browser) }}</el-descriptions-item>
        <el-descriptions-item label="操作系统">{{ formatEmpty(currentLog.os) }}</el-descriptions-item>
        <el-descriptions-item label="登录时间" :span="2">{{ formatDateTime(currentLog.loginTime) }}</el-descriptions-item>
        <el-descriptions-item label="提示信息" :span="2">{{ formatEmpty(currentLog.msg) }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 登录日志：对接 GET /system/loginlogs（分页查询，后端未提供删除接口）。
// 查询字段：pageNum,pageSize,username（模糊）,status,beginTime,endTime；
// beginTime/endTime 为 LocalDateTime，使用 ISO 格式 YYYY-MM-DDTHH:mm:ss 提交。
import { onMounted, reactive, ref } from 'vue'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import { listLoginLogs } from '@/api/system/loginlog'
import { LOG_STATUS_OPTIONS } from '@/utils/constants'
import { formatDateTime, formatEmpty } from '@/utils/format'

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  username: '',
  status: '',
  timeRange: []
})

const defaultTime = [new Date(2000, 1, 1, 0, 0, 0), new Date(2000, 1, 1, 23, 59, 59)]

const list = ref([])
const total = ref(0)
const loading = ref(false)
const columns = ref([
  { prop: 'username', label: '登录账号' },
  { prop: 'ip', label: '登录 IP' },
  { prop: 'browser', label: '浏览器' },
  { prop: 'os', label: '操作系统' },
  { prop: 'status', label: '状态' },
  { prop: 'msg', label: '提示信息' },
  { prop: 'loginTime', label: '登录时间' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

async function fetchList() {
  loading.value = true
  try {
    const range = Array.isArray(query.timeRange) ? query.timeRange : []
    const data = await listLoginLogs({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      username: query.username,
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
  query.username = ''
  query.status = ''
  query.timeRange = []
  query.pageNum = 1
  fetchList()
}

const detailVisible = ref(false)
const currentLog = ref(null)

function openDetail(row) {
  currentLog.value = row
  detailVisible.value = true
}

onMounted(fetchList)
</script>

<style scoped>
:deep(.el-descriptions__label) {
  width: 92px;
  font-weight: 500;
  color: #526176;
  white-space: nowrap;
}
</style>
