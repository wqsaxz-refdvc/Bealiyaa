<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="警情编号" prop="code">
          <el-input v-model="query.code" placeholder="警情编号" clearable style="width: 150px" />
        </el-form-item>
        <el-form-item label="标题" prop="title">
          <el-input v-model="query.title" placeholder="警情标题" clearable style="width: 160px" />
        </el-form-item>
        <el-form-item label="警情类型" prop="alarmType">
          <DictSelect v-model="query.alarmType" type="ALARM_TYPE" placeholder="全部" style="width: 130px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="紧急程度" prop="level">
          <DictSelect v-model="query.level" type="ALARM_LEVEL" placeholder="全部" style="width: 110px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="处置状态" prop="status">
          <DictSelect v-model="query.status" type="ALARM_STATUS" placeholder="全部" style="width: 110px" />
        </el-form-item>
        <el-form-item v-if="!collapsed && deptReady" label="所属部门">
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
        <el-form-item v-if="!collapsed" label="关联场所">
          <el-select v-model="query.placeId" placeholder="全部场所" clearable filterable style="width: 170px">
            <el-option v-for="p in placeOptions" :key="p.id" :label="placeOptionLabel(p)" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!collapsed" label="报警时间">
          <el-date-picker
            v-model="query.timeRange"
            type="datetimerange"
            value-format="YYYY-MM-DD HH:mm:ss"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            style="width: 340px"
          />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="仅看我承办的">
          <el-switch v-model="query.onlyMine" />
        </el-form-item>
      </template>
    </SearchForm>

    <div class="table-card">
      <TableToolbar
        v-model:columns="columns"
        show-add
        add-permi="alarm:add"
        show-export
        export-permi="alarm:export"
        :exporting="exporting"
        :refreshing="loading"
        @add="openCreate"
        @export="handleExport"
        @refresh="fetchList"
      />

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无警情数据">
        <el-table-column v-if="showCol('code')" prop="code" label="警情编号" width="150" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code || '-' }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('title')" prop="title" label="标题" min-width="170" show-overflow-tooltip />
        <el-table-column v-if="showCol('alarmType')" prop="alarmType" label="类型" width="90" align="center">
          <template #default="{ row }"><DictTag type="ALARM_TYPE" :value="row.alarmType" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('level')" prop="level" label="紧急程度" width="96" align="center">
          <template #default="{ row }"><DictTag type="ALARM_LEVEL" :value="row.level" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="92" align="center">
          <template #default="{ row }"><DictTag type="ALARM_STATUS" :value="row.status" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('address')" prop="address" label="发生地点" min-width="180" show-overflow-tooltip />
        <el-table-column v-if="showCol('reporter')" prop="reporter" label="报警人" width="96" show-overflow-tooltip />
        <el-table-column v-if="showCol('alarmTime')" prop="alarmTime" label="报警时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.alarmTime) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('deptName')" prop="deptName" label="接警单位" min-width="130" show-overflow-tooltip />
        <el-table-column v-if="showCol('handleUserName')" prop="handleUserName" label="承办人" width="96" show-overflow-tooltip />
        <el-table-column label="操作" width="216" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button v-has-permi="'alarm:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="row.status !== 'CLOSED'" v-has-permi="'alarm:handle'" link type="primary" @click="openHandle(row)">处警</el-button>
              <ConfirmButton
                v-has-permi="'alarm:delete'"
                :message="'确定删除警情「' + (row.title || row.code || '') + '」吗？删除后不可恢复。'"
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

    <!-- 新增 / 编辑警情 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="800px" :close-on-click-modal="false" append-to-body>
      <el-alert
        v-if="!isEdit"
        type="info"
        :closable="false"
        show-icon
        title="警情编号由系统自动生成；承办人默认取当前登录人（创建人）；新增后初始状态为待处理。"
        style="margin-bottom: 12px"
      />
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="formRules" label-width="96px">
        <el-row :gutter="16">
          <el-col :span="24">
            <el-form-item label="警情标题" prop="title">
              <el-input v-model="form.title" placeholder="请输入警情标题" maxlength="100" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="警情类型" prop="alarmType">
              <DictSelect v-model="form.alarmType" type="ALARM_TYPE" :clearable="false" placeholder="请选择警情类型" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="紧急程度" prop="level">
              <DictSelect v-model="form.level" type="ALARM_LEVEL" :clearable="false" placeholder="请选择紧急程度" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="报警时间" prop="alarmTime">
              <el-date-picker
                v-model="form.alarmTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择报警时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="警情来源" prop="source">
              <DictSelect v-model="form.source" type="ALARM_SOURCE" :clearable="false" placeholder="请选择警情来源" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="关联场所" prop="placeId">
              <el-select v-model="form.placeId" placeholder="选填，可关联场所" clearable filterable style="width: 100%">
                <el-option v-for="p in placeOptions" :key="p.id" :label="placeOptionLabel(p)" :value="p.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="deptReady" label="接警单位" prop="deptId">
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
            <el-form-item v-else label="接警单位">
              <span class="text-muted">{{ form.deptName || '默认当前登录人部门' }}</span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="发生地点" prop="address">
              <el-input v-model="form.address" placeholder="请输入发生地点" maxlength="255" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="报警人" prop="reporter">
              <el-input v-model="form.reporter" placeholder="选填" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="报警人电话" prop="reporterPhone">
              <el-input v-model="form.reporterPhone" :placeholder="isEdit ? '留空表示保持原值' : '选填'" maxlength="20" />
              <div v-if="isEdit" class="form-tip">
                当前号码：{{ editCurrentPhone || '未填写' }}（按权限脱敏展示）；留空表示保持原值，填写则覆盖。
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="经度" prop="longitude">
              <el-input-number
                v-model="form.longitude"
                :min="-180"
                :max="180"
                :precision="6"
                :controls="false"
                placeholder="选填，如 116.397128"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="纬度" prop="latitude">
              <el-input-number
                v-model="form.latitude"
                :min="-90"
                :max="90"
                :precision="6"
                :controls="false"
                placeholder="选填，如 39.916527"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="警情描述" prop="description">
              <el-input v-model="form.description" type="textarea" :rows="3" placeholder="请输入警情详细描述" />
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

    <!-- 警情详情 -->
    <el-drawer v-model="detailVisible" title="警情详情" size="660px" append-to-body>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="警情编号">
              <span class="code-text">{{ detail.code || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="处置状态">
              <DictTag type="ALARM_STATUS" :value="detail.status" />
              <el-tag v-if="detail.isWarning === 1" type="danger" size="small" style="margin-left: 6px">预警</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="警情标题" :span="2">{{ detail.title || '-' }}</el-descriptions-item>
            <el-descriptions-item label="警情类型">
              <DictTag type="ALARM_TYPE" :value="detail.alarmType" />
            </el-descriptions-item>
            <el-descriptions-item label="紧急程度">
              <DictTag type="ALARM_LEVEL" :value="detail.level" />
            </el-descriptions-item>
            <el-descriptions-item label="报警时间">{{ formatDateTime(detail.alarmTime) }}</el-descriptions-item>
            <el-descriptions-item label="警情来源">
              <DictTag type="ALARM_SOURCE" :value="detail.source" />
            </el-descriptions-item>
            <el-descriptions-item label="发生地点" :span="2">
              <span class="pre-wrap">{{ detail.address || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="关联场所" :span="2">{{ detail.placeName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="经度">{{ detail.longitude === null || detail.longitude === undefined ? '-' : detail.longitude }}</el-descriptions-item>
            <el-descriptions-item label="纬度">{{ detail.latitude === null || detail.latitude === undefined ? '-' : detail.latitude }}</el-descriptions-item>
            <el-descriptions-item label="报警人">{{ detail.reporter || '-' }}</el-descriptions-item>
            <el-descriptions-item label="报警人电话">
              {{ detail.reporterPhone || '-' }}
              <span v-if="detail.reporterPhone && !canSensitive" class="text-muted" style="font-size: 12px">（已脱敏）</span>
            </el-descriptions-item>
            <el-descriptions-item label="接警单位">{{ detail.deptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="承办人">{{ detail.handleUserName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="警情描述" :span="2">
              <span class="pre-wrap">{{ detail.description || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="处置结果" :span="2">
              <span class="pre-wrap">{{ detail.handleResult || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="处置时间">{{ formatDateTime(detail.handleTime) }}</el-descriptions-item>
            <el-descriptions-item label="结案时间">{{ formatDateTime(detail.closeTime) }}</el-descriptions-item>
            <el-descriptions-item label="创建人">{{ detail.createBy || '-' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">
              <span class="pre-wrap">{{ detail.remark || '-' }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无详情数据" />
      </div>
    </el-drawer>

    <!-- 处警弹窗 -->
    <el-dialog v-model="handleVisible" title="警情处警" width="580px" :close-on-click-modal="false" append-to-body>
      <div v-if="handleTarget" class="handle-target">
        <div><span class="text-muted">警情：</span><strong>{{ handleTarget.title }}</strong></div>
        <div class="handle-meta">
          <span class="code-text">{{ handleTarget.code }}</span>
          <DictTag type="ALARM_STATUS" :value="handleTarget.status" />
        </div>
      </div>
      <el-form ref="handleFormRef" :model="handleForm" :rules="handleRules" label-width="88px">
        <el-form-item label="处置方式" prop="close">
          <el-radio-group v-model="handleForm.close" :disabled="handleTarget && handleTarget.status === 'PROCESSING'">
            <el-radio :value="false">进入处理中</el-radio>
            <el-radio :value="true">处警并直接结案</el-radio>
          </el-radio-group>
          <div class="form-tip">
            {{ handleTarget && handleTarget.status === 'PROCESSING'
              ? '当前警情已处于处理中，提交后将直接结案（状态变为已处理）。'
              : '选择「进入处理中」状态变为处理中；选择「处警并直接结案」状态直接变为已处理。结案后不可再流转。' }}
          </div>
        </el-form-item>
        <el-form-item label="处置结果" prop="handleResult">
          <el-input
            v-model="handleForm.handleResult"
            type="textarea"
            :rows="4"
            placeholder="请输入处置结果（必填，最多 500 字）"
            maxlength="500"
            show-word-limit
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="handleVisible = false">取消</el-button>
        <el-button type="primary" :loading="handleSubmitting" @click="submitHandle">提交处警</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 警情管理：对接 /alarms 系列接口。
// 关键约定：
// 1) 编号由后端号段发号器生成，新增/编辑都不传 code；新增默认承办人=创建人、状态=PENDING；
// 2) 报警时间等 LocalDateTime 字段后端 JSON 格式为 yyyy-MM-dd HH:mm:ss，表单统一用该格式提交；
// 3) 编辑时报警人电话留空不提交，避免把后端按权限脱敏后的掩码回写覆盖真实号码；
// 4) 处警接口 close=true 表示处警并结案（PENDING/PROCESSING -> CLOSED），false 表示进入处理中；
//    状态为已处理(CLOSED)时隐藏处警按钮；
// 5) 部门树依赖 system:dept:query，普通民警无该权限时静默降级隐藏部门选择，由后端默认当前登录人部门。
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
  listAlarms,
  getAlarm,
  createAlarm,
  updateAlarm,
  deleteAlarm,
  handleAlarm,
  exportAlarms
} from '@/api/biz/alarm'
import { listAllPlaces } from '@/api/biz/place'
import { getDeptTree } from '@/api/system/dept'
import { useUserStore } from '@/stores/user'
import { hasPermi } from '@/utils/permission'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'AlarmPage' })

const userStore = useUserStore()
const canSensitive = computed(() => hasPermi('person:sensitive', userStore.permissions))

// ---------- 列表查询 ----------
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  code: '',
  title: '',
  alarmType: '',
  level: '',
  status: '',
  deptId: null,
  placeId: null,
  timeRange: [],
  onlyMine: false
})
const list = ref([])
const total = ref(0)
const loading = ref(false)

const columns = ref([
  { prop: 'code', label: '警情编号' },
  { prop: 'title', label: '标题' },
  { prop: 'alarmType', label: '类型' },
  { prop: 'level', label: '紧急程度' },
  { prop: 'status', label: '状态' },
  { prop: 'address', label: '发生地点' },
  { prop: 'reporter', label: '报警人' },
  { prop: 'alarmTime', label: '报警时间' },
  { prop: 'deptName', label: '接警单位' },
  { prop: 'handleUserName', label: '承办人' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

function buildFilterParams() {
  const range = Array.isArray(query.timeRange) ? query.timeRange : []
  return {
    code: query.code,
    title: query.title,
    alarmType: query.alarmType,
    level: query.level,
    status: query.status,
    deptId: query.deptId,
    placeId: query.placeId,
    beginTime: range[0] || undefined,
    endTime: range[1] || undefined,
    // 仅看我承办的：为 false 时不传，避免后端做无意义的过滤分支
    onlyMine: query.onlyMine ? true : undefined
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await listAlarms({ pageNum: query.pageNum, pageSize: query.pageSize, ...buildFilterParams() })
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
  query.title = ''
  query.alarmType = ''
  query.level = ''
  query.status = ''
  query.deptId = null
  query.placeId = null
  query.timeRange = []
  query.onlyMine = false
  query.pageNum = 1
  fetchList()
}

// ---------- 部门树 / 场所选项 ----------
const deptTree = ref([])
const deptReady = ref(false)
const deptProps = { label: 'name', children: 'children' }

async function loadDeptTree() {
  try {
    // 部门查询需要 system:dept:query；无权限时静默降级，不显示部门筛选与选择
    const data = await getDeptTree({}, { silentError: true })
    deptTree.value = Array.isArray(data) ? data : []
    deptReady.value = deptTree.value.length > 0
  } catch (error) {
    deptTree.value = []
    deptReady.value = false
  }
}

const placeOptions = ref([])

async function loadPlaceOptions() {
  try {
    const data = await listAllPlaces({ silentError: true })
    placeOptions.value = Array.isArray(data) ? data : []
  } catch (error) {
    placeOptions.value = []
  }
}

function placeOptionLabel(place) {
  if (!place) return ''
  return (place.name || '') + (place.code ? '（' + place.code + '）' : '')
}

// 编辑一条关联场所不在下拉列表里的警情时，补一条回退选项，避免选择框只显示原始 ID
function ensurePlaceOption(id, name) {
  if (id === null || id === undefined) return
  if (placeOptions.value.some((item) => item.id === id)) return
  placeOptions.value = [...placeOptions.value, { id, name: name || '场所 #' + id, code: '' }]
}

// ---------- 新增 / 编辑 ----------
const dialogVisible = ref(false)
const dialogMode = ref('create')
const dialogLoading = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const editCurrentPhone = ref('')

function createInitialForm() {
  return {
    id: null,
    title: '',
    alarmType: '',
    alarmTime: dayjs().format('YYYY-MM-DD HH:mm:ss'),
    placeId: null,
    address: '',
    longitude: null,
    latitude: null,
    reporter: '',
    reporterPhone: '',
    source: 'PHONE_110',
    level: 'NORMAL',
    deptId: null,
    deptName: '',
    description: '',
    remark: ''
  }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑警情' : '新增警情'))

const formRules = {
  title: [
    { required: true, message: '请输入警情标题', trigger: 'blur' },
    { max: 100, message: '警情标题长度不能超过 100', trigger: 'blur' }
  ],
  alarmType: [{ required: true, message: '请选择警情类型', trigger: 'change' }],
  alarmTime: [{ required: true, message: '请选择报警时间', trigger: 'change' }],
  address: [
    { required: true, message: '请输入发生地点', trigger: 'blur' },
    { max: 255, message: '发生地点长度不能超过 255', trigger: 'blur' }
  ],
  reporter: [{ max: 50, message: '报警人长度不能超过 50', trigger: 'blur' }],
  reporterPhone: [{ max: 20, message: '报警人电话长度不能超过 20', trigger: 'blur' }],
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

function toNumberOrNull(value) {
  if (value === null || value === undefined || value === '') return null
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

function fillFormFromRecord(record) {
  Object.assign(form, createInitialForm(), {
    id: record.id,
    title: record.title || '',
    alarmType: record.alarmType || '',
    alarmTime: record.alarmTime || '',
    placeId: record.placeId === undefined ? null : record.placeId,
    address: record.address || '',
    longitude: record.longitude === undefined ? null : record.longitude,
    latitude: record.latitude === undefined ? null : record.latitude,
    reporter: record.reporter || '',
    // 编辑态不预填手机号：接口返回可能是掩码，留空表示保持原值
    reporterPhone: '',
    source: record.source || 'PHONE_110',
    level: record.level || 'NORMAL',
    deptId: record.deptId === undefined ? null : record.deptId,
    deptName: record.deptName || '',
    description: record.description || '',
    remark: record.remark || ''
  })
}

function openCreate() {
  dialogMode.value = 'create'
  Object.assign(form, createInitialForm(), { deptId: query.deptId || null })
  editCurrentPhone.value = ''
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
}

async function openEdit(row) {
  dialogMode.value = 'edit'
  fillFormFromRecord(row)
  editCurrentPhone.value = row.reporterPhone || ''
  ensurePlaceOption(row.placeId, row.placeName)
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
  dialogLoading.value = true
  try {
    // 列表字段可能不完整，编辑前取一次详情兜底（同时触发后端数据范围校验）
    const detail = await getAlarm(row.id)
    fillFormFromRecord(detail)
    editCurrentPhone.value = detail.reporterPhone || ''
    ensurePlaceOption(detail.placeId, detail.placeName)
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
    const phone = trimText(form.reporterPhone)
    const payload = {
      title: trimText(form.title),
      alarmType: form.alarmType,
      alarmTime: form.alarmTime,
      // 显式传 null 表示解除场所关联（AlarmUpdateRequest 用字段是否出现区分「不传」与「传 null」）
      placeId: form.placeId === undefined ? null : form.placeId,
      address: trimText(form.address),
      longitude: toNumberOrNull(form.longitude),
      latitude: toNumberOrNull(form.latitude),
      reporter: trimText(form.reporter),
      source: form.source || undefined,
      level: form.level || undefined,
      description: trimText(form.description),
      remark: trimText(form.remark)
    }
    // 手机号留空不传该字段：新增时后端按空处理，编辑时保持原值，避免掩码回写
    if (phone) payload.reporterPhone = phone
    if (form.deptId !== null && form.deptId !== undefined && form.deptId !== '') payload.deptId = form.deptId

    if (isEdit.value) {
      await updateAlarm(form.id, payload)
      ElMessage.success('警情修改成功')
    } else {
      await createAlarm(payload)
      ElMessage.success('警情新增成功')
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
    detail.value = await getAlarm(id)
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

// ---------- 处警 ----------
const handleVisible = ref(false)
const handleSubmitting = ref(false)
const handleFormRef = ref(null)
const handleTarget = ref(null)
const handleForm = reactive({ handleResult: '', close: false })

const handleRules = {
  close: [{ required: true, message: '请选择处置方式', trigger: 'change' }],
  handleResult: [
    { required: true, message: '请输入处置结果', trigger: 'blur' },
    { max: 500, message: '处置结果长度不能超过 500', trigger: 'blur' }
  ]
}

function openHandle(row) {
  handleTarget.value = row
  handleForm.handleResult = ''
  // 处理中的警情再次处警只能结案；待处理警情默认进入处理中，也可选择直接结案
  handleForm.close = row.status === 'PROCESSING'
  handleVisible.value = true
  clearValidateSafely(handleFormRef.value)
}

async function submitHandle() {
  if (!handleFormRef.value || !handleTarget.value || handleSubmitting.value) return
  try {
    await handleFormRef.value.validate()
  } catch (error) {
    return
  }
  handleSubmitting.value = true
  const target = handleTarget.value
  try {
    await handleAlarm(target.id, {
      handleResult: trimText(handleForm.handleResult),
      close: !!handleForm.close
    })
    ElMessage.success(handleForm.close ? '警情已处警并结案' : '警情已进入处理中')
    handleVisible.value = false
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === target.id) loadDetail(target.id)
  } catch (error) {
    // 拦截器已提示（含状态已变化等并发冲突）
  } finally {
    handleSubmitting.value = false
  }
}

// ---------- 删除 ----------
const deletingId = ref(null)

async function handleDelete(row) {
  deletingId.value = row.id
  try {
    await deleteAlarm(row.id)
    ElMessage.success('警情删除成功')
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === row.id) detailVisible.value = false
  } catch (error) {
    // 拦截器已提示
  } finally {
    deletingId.value = null
  }
}

// ---------- 导出 ----------
const exporting = ref(false)

function parseFileName(disposition, fallback) {
  if (disposition) {
    // 优先解析 RFC 5987 的 filename*=UTF-8''xxx（中文文件名的标准写法）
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
  window.setTimeout(() => window.URL.revokeObjectURL(url), 1000)
}

async function handleExport() {
  if (exporting.value) return
  exporting.value = true
  try {
    const response = await exportAlarms(buildFilterParams())
    const blob = response && response.data
    if (!(blob instanceof Blob) || blob.size === 0) {
      ElMessage.warning('导出数据为空或导出失败')
      return
    }
    // 后端异常时可能以 JSON 返回文件流内容，这里识别后提示真实错误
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
    const fallback = '警情列表_' + dayjs().format('YYYYMMDDHHmmss') + '.xlsx'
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
  loadPlaceOptions()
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

.handle-target {
  padding: 10px 12px;
  margin-bottom: 14px;
  background: #f6f8fb;
  border-radius: 8px;
}

.handle-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 6px;
}

:deep(.el-drawer__body) {
  padding-top: 12px;
}
</style>
