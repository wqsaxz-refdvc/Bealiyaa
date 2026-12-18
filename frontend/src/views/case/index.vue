<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="案件编号" prop="code">
          <el-input v-model="query.code" placeholder="案件编号" clearable style="width: 150px" />
        </el-form-item>
        <el-form-item label="案件名称" prop="name">
          <el-input v-model="query.name" placeholder="案件名称" clearable style="width: 160px" />
        </el-form-item>
        <el-form-item label="案件类型" prop="caseType">
          <DictSelect v-model="query.caseType" type="CASE_TYPE" placeholder="全部" style="width: 130px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="案件状态" prop="status">
          <DictSelect v-model="query.status" type="CASE_STATUS" placeholder="全部" style="width: 120px" />
        </el-form-item>
        <el-form-item v-if="!collapsed && deptReady" label="办案部门">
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
        <el-form-item v-if="!collapsed" label="立案时间">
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
      </template>
    </SearchForm>

    <div class="table-card">
      <TableToolbar
        v-model:columns="columns"
        show-add
        add-permi="case:add"
        show-export
        export-permi="case:query"
        :exporting="exporting"
        :refreshing="loading"
        @add="openCreate"
        @export="handleExport"
        @refresh="fetchList"
      />

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无案件数据">
        <el-table-column v-if="showCol('code')" prop="code" label="案件编号" width="150" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code || '-' }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('name')" prop="name" label="案件名称" min-width="170" show-overflow-tooltip />
        <el-table-column v-if="showCol('caseType')" prop="caseType" label="类型" width="96" align="center">
          <template #default="{ row }"><DictTag type="CASE_TYPE" :value="row.caseType" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('status')" prop="status" label="状态" width="96" align="center">
          <template #default="{ row }"><DictTag type="CASE_STATUS" :value="row.status" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('filingTime')" prop="filingTime" label="立案时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.filingTime) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('deptName')" prop="deptName" label="办案部门" min-width="130" show-overflow-tooltip />
        <el-table-column v-if="showCol('officerName')" prop="officerName" label="承办民警" width="100" show-overflow-tooltip />
        <el-table-column v-if="showCol('amount')" prop="amount" label="涉案金额" width="120" align="right">
          <template #default="{ row }">{{ row.amount === null || row.amount === undefined ? '-' : '¥' + formatMoney(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="232" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button v-has-permi="'case:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <ConfirmButton
                v-if="canCloseStatus(row.status)"
                v-has-permi="'case:close'"
                button-type="primary"
                :title="'结案确认'"
                :message="'确定将案件「' + (row.name || row.code || '') + '」结案吗？结案后状态不可回退。'"
                :loading="closingId === row.id"
                @confirm="handleClose(row)"
              >结案</ConfirmButton>
              <ConfirmButton
                v-has-permi="'case:delete'"
                :message="'确定删除案件「' + (row.name || row.code || '') + '」吗？删除后关联人员一并移除，且不可恢复。'"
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

    <!-- 新增 / 编辑案件 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="800px" :close-on-click-modal="false" append-to-body>
      <el-alert
        v-if="!isEdit"
        type="info"
        :closable="false"
        show-icon
        title="案件编号由系统自动生成；办案部门、承办民警不选时默认取当前登录人及所在部门；新建状态只能为未立案或已立案。"
        style="margin-bottom: 12px"
      />
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="formRules" label-width="96px">
        <el-row :gutter="16">
          <el-col :span="24">
            <el-form-item label="案件名称" prop="name">
              <el-input v-model="form.name" placeholder="请输入案件名称" maxlength="100" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="案件类型" prop="caseType">
              <DictSelect v-model="form.caseType" type="CASE_TYPE" :clearable="false" placeholder="请选择案件类型" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="立案时间" prop="filingTime">
              <el-date-picker
                v-model="form.filingTime"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择立案时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="案件状态" prop="status">
              <el-select v-model="form.status" :disabled="statusLocked" placeholder="请选择状态" style="width: 100%">
                <el-option v-for="opt in statusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
              <div class="form-tip">{{ statusHint }}</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="涉案金额" prop="amount">
              <el-input-number
                v-model="form.amount"
                :min="0"
                :max="9999999999.99"
                :precision="2"
                :step="100"
                :controls="false"
                placeholder="选填，单位：元"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来源警情" prop="alarmId">
              <el-select v-model="form.alarmId" placeholder="选填，可关联来源警情" clearable filterable style="width: 100%">
                <el-option v-for="item in alarmOptions" :key="item.id" :label="alarmOptionLabel(item)" :value="item.id" />
              </el-select>
              <div class="form-tip">来源警情需在当前登录人的数据范围内；列表为空可能是暂无数据或无警情查询权限。</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="案发场所" prop="placeId">
              <el-select v-model="form.placeId" placeholder="选填，可关联案发场所" clearable filterable style="width: 100%">
                <el-option v-for="item in placeOptions" :key="item.id" :label="placeOptionLabel(item)" :value="item.id" />
              </el-select>
              <div class="form-tip">案发场所需在当前登录人的可见范围内。</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="deptReady" label="办案部门" prop="deptId">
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
            <el-form-item v-else label="办案部门">
              <span class="text-muted">{{ form.deptName || '默认当前登录人部门' }}</span>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="承办民警">
              <span class="text-muted">{{ isEdit ? (form.officerName || '保持不变') : '默认当前登录人' }}</span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="案件描述" prop="description">
              <el-input v-model="form.description" type="textarea" :rows="3" placeholder="请输入案件描述" />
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

    <!-- 案件详情 -->
    <el-drawer v-model="detailVisible" title="案件详情" size="720px" append-to-body>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="案件编号">
              <span class="code-text">{{ detail.code || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="案件状态">
              <DictTag type="CASE_STATUS" :value="detail.status" />
            </el-descriptions-item>
            <el-descriptions-item label="案件名称" :span="2">{{ detail.name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="案件类型">
              <DictTag type="CASE_TYPE" :value="detail.caseType" />
            </el-descriptions-item>
            <el-descriptions-item label="立案时间">{{ formatDateTime(detail.filingTime) }}</el-descriptions-item>
            <el-descriptions-item label="办案部门">{{ detail.deptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="承办民警">{{ detail.officerName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="涉案金额">
              {{ detail.amount === null || detail.amount === undefined ? '-' : '¥' + formatMoney(detail.amount) }}
            </el-descriptions-item>
            <el-descriptions-item label="结案时间">{{ formatDateTime(detail.closeTime) }}</el-descriptions-item>
            <el-descriptions-item label="来源警情">{{ detail.alarmCode || '-' }}</el-descriptions-item>
            <el-descriptions-item label="案发场所">{{ detail.placeName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="案件描述" :span="2">
              <span class="pre-wrap">{{ detail.description || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">
              <span class="pre-wrap">{{ detail.remark || '-' }}</span>
            </el-descriptions-item>
          </el-descriptions>

          <div class="section-head">
            <span class="section-title">关联人员（{{ personCount }}）</span>
            <el-button
              v-has-permi="'case:person'"
              type="primary"
              size="small"
              :icon="Edit"
              :disabled="!detail"
              @click="openPersonDialog"
            >维护关联人员</el-button>
          </div>
          <el-table :data="detail.persons || []" border size="small" empty-text="暂未关联人员（嫌疑人 / 受害人 / 证人）">
            <el-table-column prop="personName" label="姓名" min-width="96" show-overflow-tooltip />
            <el-table-column prop="personCode" label="人员编号" min-width="130" show-overflow-tooltip />
            <el-table-column label="角色" width="100" align="center">
              <template #default="{ row }"><DictTag type="CASE_PERSON_ROLE" :value="row.roleType" /></template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
          </el-table>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无详情数据" />
      </div>
    </el-drawer>

    <!-- 维护关联人员 -->
    <el-dialog v-model="personDialogVisible" title="维护关联人员" width="880px" :close-on-click-modal="false" append-to-body>
      <div class="form-tip" style="margin-bottom: 10px">
        保存采用覆盖式更新：下方列表会整体替换该案件当前关联人员；清空全部行后保存即解除所有人员关联。
        <span v-if="personLoadFailed" class="warn-text">人员搜索加载失败（可能需要人员查询权限），可尝试重新输入关键字搜索。</span>
      </div>
      <el-form ref="personFormRef" :model="personForm" label-width="0">
        <el-table class="person-table" :data="personForm.rows" border size="small" empty-text="暂未关联人员，点击下方「添加人员」">
          <el-table-column label="人员" min-width="250">
            <template #default="{ row, $index }">
              <el-form-item :prop="'rows.' + $index + '.personId'" :rules="personIdRules">
                <el-select
                  v-model="row.personId"
                  placeholder="输入姓名搜索并选择人员"
                  filterable
                  remote
                  reserve-keyword
                  :remote-method="searchPersons"
                  :loading="personSearchLoading"
                  style="width: 100%"
                >
                  <el-option v-for="p in personOptions" :key="p.id" :label="personOptionLabel(p)" :value="p.id" />
                </el-select>
              </el-form-item>
            </template>
          </el-table-column>
          <el-table-column label="角色" width="150">
            <template #default="{ row, $index }">
              <el-form-item :prop="'rows.' + $index + '.roleType'" :rules="roleTypeRules">
                <DictSelect v-model="row.roleType" type="CASE_PERSON_ROLE" :clearable="false" placeholder="选择角色" style="width: 100%" />
              </el-form-item>
            </template>
          </el-table-column>
          <el-table-column label="备注" min-width="200">
            <template #default="{ row, $index }">
              <el-form-item :prop="'rows.' + $index + '.remark'" :rules="remarkRules">
                <el-input v-model="row.remark" placeholder="选填" maxlength="255" />
              </el-form-item>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="76" align="center">
            <template #default="{ $index }">
              <el-button link type="danger" @click="removePersonRow($index)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-form>
      <el-button type="primary" plain :icon="Plus" style="margin-top: 10px" @click="addPersonRow">添加人员</el-button>
      <template #footer>
        <el-button @click="personDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="personSaving" @click="submitPersons">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 案件管理：对接 /cases 系列接口。
// 关键约定：
// 1) CaseQuery 的 beginTime/endTime 带 @DateTimeFormat("yyyy-MM-dd HH:mm:ss")，查询参数与 JSON 体
//    （filingTime）统一用 yyyy-MM-dd HH:mm:ss 格式提交，避免 400；
// 2) 状态机：NOT_FILED -> FILED -> INVESTIGATING -> CLOSED，允许 FILED -> CLOSED，不允许回退/越级；
//    新建仅允许 NOT_FILED / FILED，编辑时下拉只给出当前状态与合法的下一状态；
// 3) 关联人员保存接口 PUT /cases/{id}/persons 的请求体是原始 JSON 数组，空数组表示清空；
// 4) 导出权限在后端是 case:query（见 CaseController#export）；
// 5) 部门树依赖 system:dept:query，无权限时静默降级隐藏部门选择。
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Edit } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import DictSelect from '@/components/DictSelect.vue'
import DictTag from '@/components/DictTag.vue'
import {
  listCases,
  getCase,
  createCase,
  updateCase,
  deleteCase,
  saveCasePersons,
  closeCase,
  exportCases
} from '@/api/biz/case'
import { listAlarmOptions } from '@/api/biz/alarm'
import { listAllPlaces } from '@/api/biz/place'
import { listPersons } from '@/api/biz/person'
import { getDeptTree } from '@/api/system/dept'
import { formatDateTime, formatMoney } from '@/utils/format'

defineOptions({ name: 'CasePage' })

// 与后端 CaseServiceImpl.TRANSITIONS 保持一致的状态机
const STATUS_LABELS = {
  NOT_FILED: '未立案',
  FILED: '已立案',
  INVESTIGATING: '侦查中',
  CLOSED: '已结案'
}
const STATUS_TRANSITIONS = {
  NOT_FILED: ['FILED'],
  FILED: ['INVESTIGATING', 'CLOSED'],
  INVESTIGATING: ['CLOSED'],
  CLOSED: []
}

function canCloseStatus(status) {
  return status === 'FILED' || status === 'INVESTIGATING'
}

// ---------- 列表查询 ----------
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  code: '',
  name: '',
  caseType: '',
  status: '',
  deptId: null,
  timeRange: []
})
const list = ref([])
const total = ref(0)
const loading = ref(false)

const columns = ref([
  { prop: 'code', label: '案件编号' },
  { prop: 'name', label: '案件名称' },
  { prop: 'caseType', label: '类型' },
  { prop: 'status', label: '状态' },
  { prop: 'filingTime', label: '立案时间' },
  { prop: 'deptName', label: '办案部门' },
  { prop: 'officerName', label: '承办民警' },
  { prop: 'amount', label: '涉案金额' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

function buildFilterParams() {
  const range = Array.isArray(query.timeRange) ? query.timeRange : []
  return {
    code: query.code,
    name: query.name,
    caseType: query.caseType,
    status: query.status,
    deptId: query.deptId,
    beginTime: range[0] || undefined,
    endTime: range[1] || undefined
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await listCases({ pageNum: query.pageNum, pageSize: query.pageSize, ...buildFilterParams() })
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
  query.name = ''
  query.caseType = ''
  query.status = ''
  query.deptId = null
  query.timeRange = []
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

// ---------- 警情 / 场所下拉选项 ----------
const alarmOptions = ref([])
const placeOptions = ref([])

function alarmOptionLabel(item) {
  if (!item) return ''
  const code = item.code ? '[' + item.code + ']' : ''
  const title = item.title || ('警情 #' + item.id)
  return (code + ' ' + title).trim()
}

function placeOptionLabel(item) {
  if (!item) return ''
  return (item.name || '场所 #' + item.id) + (item.code ? '（' + item.code + '）' : '')
}

function ensureAlarmOption(id, alarmCode) {
  if (id === null || id === undefined) return
  if (alarmOptions.value.some((item) => item.id === id)) return
  alarmOptions.value = [
    ...alarmOptions.value,
    { id, code: '', title: alarmCode ? '警情 ' + alarmCode : '警情 #' + id }
  ]
}

function ensurePlaceOption(id, placeName) {
  if (id === null || id === undefined) return
  if (placeOptions.value.some((item) => item.id === id)) return
  placeOptions.value = [...placeOptions.value, { id, name: placeName || '场所 #' + id, code: '' }]
}

async function ensureAlarmOptions() {
  try {
    const data = await listAlarmOptions({ silentError: true })
    const fetched = Array.isArray(data) ? data : []
    // 保留已回填的回退项（编辑时来源警情可能不在前一次拉取结果里）
    const fallback = alarmOptions.value.filter((item) => !fetched.some((x) => x.id === item.id))
    alarmOptions.value = [...fetched, ...fallback]
  } catch (error) {
    // 无警情查询权限或接口异常时保持现有选项（可能为空）
  }
}

async function ensurePlaceOptions() {
  try {
    const data = await listAllPlaces({ silentError: true })
    const fetched = Array.isArray(data) ? data : []
    const fallback = placeOptions.value.filter((item) => !fetched.some((x) => x.id === item.id))
    placeOptions.value = [...fetched, ...fallback]
  } catch (error) {
    // 无场所查询权限或接口异常时保持现有选项（可能为空）
  }
}

// ---------- 新增 / 编辑 ----------
const dialogVisible = ref(false)
const dialogMode = ref('create')
const dialogLoading = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const originStatus = ref('NOT_FILED')

function createInitialForm() {
  return {
    id: null,
    name: '',
    caseType: '',
    filingTime: dayjs().format('YYYY-MM-DD HH:mm:ss'),
    status: 'NOT_FILED',
    alarmId: null,
    placeId: null,
    deptId: null,
    deptName: '',
    officerName: '',
    amount: null,
    description: '',
    remark: ''
  }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑案件' : '新增案件'))
const statusLocked = computed(() => isEdit.value && originStatus.value === 'CLOSED')

// 新建只给出后端允许的 NOT_FILED / FILED；编辑按当前状态给出当前值与合法下一状态
const statusOptions = computed(() => {
  if (!isEdit.value) {
    return [
      { value: 'NOT_FILED', label: '未立案' },
      { value: 'FILED', label: '已立案' }
    ]
  }
  const from = originStatus.value
  const values = [from, ...(STATUS_TRANSITIONS[from] || [])]
  return Array.from(new Set(values)).map((value) => ({ value, label: STATUS_LABELS[value] || value }))
})

const statusHint = computed(() => {
  if (!isEdit.value) return '新建案件状态只能为「未立案」或「已立案」，后续按状态机向前流转。'
  if (originStatus.value === 'CLOSED') return '案件已结案，状态不可再变更。'
  const next = (STATUS_TRANSITIONS[originStatus.value] || []).map((v) => STATUS_LABELS[v] || v)
  return '当前状态「' + (STATUS_LABELS[originStatus.value] || originStatus.value) + '」，可流转到：' + (next.join('、') || '无') + '（不允许回退或越级）。'
})

const formRules = {
  name: [
    { required: true, message: '请输入案件名称', trigger: 'blur' },
    { max: 100, message: '案件名称长度不能超过 100', trigger: 'blur' }
  ],
  caseType: [{ required: true, message: '请选择案件类型', trigger: 'change' }],
  filingTime: [{ required: true, message: '请选择立案时间', trigger: 'change' }],
  status: [{ required: true, message: '请选择案件状态', trigger: 'change' }],
  amount: [
    {
      validator: (rule, value, callback) => {
        if (value === null || value === undefined || value === '') return callback()
        const num = Number(value)
        if (!Number.isFinite(num)) return callback(new Error('涉案金额必须为数字'))
        if (num < 0) return callback(new Error('涉案金额不能为负数'))
        if (num > 9999999999.99) return callback(new Error('涉案金额最多 10 位整数、2 位小数'))
        callback()
      },
      trigger: 'change'
    }
  ],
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
    caseType: record.caseType || '',
    filingTime: record.filingTime || '',
    status: record.status || 'NOT_FILED',
    alarmId: record.alarmId === undefined ? null : record.alarmId,
    placeId: record.placeId === undefined ? null : record.placeId,
    deptId: record.deptId === undefined ? null : record.deptId,
    deptName: record.deptName || '',
    officerName: record.officerName || '',
    amount: record.amount === undefined ? null : record.amount,
    description: record.description || '',
    remark: record.remark || ''
  })
  originStatus.value = record.status || 'NOT_FILED'
}

function openCreate() {
  dialogMode.value = 'create'
  originStatus.value = ''
  Object.assign(form, createInitialForm(), { deptId: query.deptId || null })
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
  ensureAlarmOptions()
  ensurePlaceOptions()
}

async function openEdit(row) {
  dialogMode.value = 'edit'
  fillFormFromRecord(row)
  ensureAlarmOption(row.alarmId, row.alarmCode)
  ensurePlaceOption(row.placeId, row.placeName)
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
  dialogLoading.value = true
  ensureAlarmOptions()
  ensurePlaceOptions()
  try {
    const detail = await getCase(row.id)
    fillFormFromRecord(detail)
    ensureAlarmOption(detail.alarmId, detail.alarmCode)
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
    const payload = {
      name: trimText(form.name),
      caseType: form.caseType,
      filingTime: form.filingTime,
      status: form.status,
      alarmId: form.alarmId === undefined ? null : form.alarmId,
      placeId: form.placeId === undefined ? null : form.placeId,
      amount: form.amount === null || form.amount === undefined || form.amount === '' ? null : Number(form.amount),
      description: trimText(form.description),
      remark: trimText(form.remark)
    }
    if (form.deptId !== null && form.deptId !== undefined && form.deptId !== '') payload.deptId = form.deptId

    if (isEdit.value) {
      await updateCase(form.id, payload)
      ElMessage.success('案件修改成功')
    } else {
      await createCase(payload)
      ElMessage.success('案件新增成功')
      query.pageNum = 1
    }
    dialogVisible.value = false
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === form.id) loadDetail(form.id)
  } catch (error) {
    // 错误提示由请求拦截器统一处理（含状态机非法流转）
  } finally {
    submitting.value = false
  }
}

// ---------- 详情 ----------
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
const personCount = computed(() => {
  const persons = detail.value && detail.value.persons
  return Array.isArray(persons) ? persons.length : 0
})

async function loadDetail(id) {
  detailLoading.value = true
  try {
    detail.value = await getCase(id)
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

// ---------- 维护关联人员 ----------
const personDialogVisible = ref(false)
const personSaving = ref(false)
const personFormRef = ref(null)
const personForm = reactive({ rows: [] })
const personOptions = ref([])
const personSearchLoading = ref(false)
const personLoadFailed = ref(false)

const personIdRules = [{ required: true, message: '请选择人员', trigger: 'change' }]
const roleTypeRules = [{ required: true, message: '请选择角色', trigger: 'change' }]
const remarkRules = [{ max: 255, message: '备注长度不能超过 255', trigger: 'blur' }]

function personOptionLabel(person) {
  if (!person) return ''
  return (person.name || '人员 #' + person.id) + (person.code ? '（' + person.code + '）' : '')
}

function openPersonDialog() {
  if (!detail.value) return
  const existing = Array.isArray(detail.value.persons) ? detail.value.persons : []
  // 先把已关联人员并入选项，保证远程搜索未返回该人员时下拉框仍能显示姓名
  const merged = [...personOptions.value]
  existing.forEach((p) => {
    if (!merged.some((o) => o.id === p.personId)) {
      merged.push({ id: p.personId, name: p.personName || '', code: p.personCode || '' })
    }
  })
  personOptions.value = merged
  personForm.rows = existing.map((p) => ({
    personId: p.personId === undefined ? null : p.personId,
    roleType: p.roleType || '',
    remark: p.remark || ''
  }))
  personDialogVisible.value = true
  clearValidateSafely(personFormRef.value)
  searchPersons('')
}

async function searchPersons(keyword) {
  personSearchLoading.value = true
  try {
    const data = await listPersons(
      { pageNum: 1, pageSize: 50, name: trimText(keyword) || undefined },
      { silentError: true }
    )
    const records = Array.isArray(data && data.records) ? data.records : []
    const next = records.map((r) => ({ id: r.id, name: r.name || '', code: r.code || '' }))
    // 保留已选中人员，避免输入关键字后当前选中项的标签丢失
    const selectedIds = new Set(personForm.rows.map((r) => r.personId).filter((id) => id !== null && id !== undefined))
    personOptions.value.forEach((item) => {
      if (selectedIds.has(item.id) && !next.some((n) => n.id === item.id)) next.push(item)
    })
    personOptions.value = next
    personLoadFailed.value = false
  } catch (error) {
    personLoadFailed.value = true
  } finally {
    personSearchLoading.value = false
  }
}

function addPersonRow() {
  personForm.rows.push({ personId: null, roleType: '', remark: '' })
}

function removePersonRow(index) {
  personForm.rows.splice(index, 1)
  clearValidateSafely(personFormRef.value)
}

async function submitPersons() {
  if (!personFormRef.value || !detail.value || personSaving.value) return
  try {
    await personFormRef.value.validate()
  } catch (error) {
    return
  }
  const caseId = detail.value.id
  const payload = personForm.rows.map((row) => ({
    personId: row.personId,
    roleType: row.roleType,
    remark: trimText(row.remark)
  }))
  // 后端对 (personId, roleType) 有唯一约束，前端先做一次查重给出明确提示
  const keys = new Set()
  for (let i = 0; i < payload.length; i += 1) {
    const key = payload[i].personId + ':' + payload[i].roleType
    if (keys.has(key)) {
      ElMessage.warning('同一人员不能重复关联相同角色，请检查第 ' + (i + 1) + ' 行')
      return
    }
    keys.add(key)
  }
  personSaving.value = true
  try {
    // 请求体直接是原始 JSON 数组，空数组表示清空关联人员
    await saveCasePersons(caseId, payload)
    ElMessage.success('关联人员保存成功')
    personDialogVisible.value = false
    await loadDetail(caseId)
    fetchList()
  } catch (error) {
    // 拦截器已提示（如人员不存在、无权限关联等）
  } finally {
    personSaving.value = false
  }
}

// ---------- 结案 ----------
const closingId = ref(null)

async function handleClose(row) {
  closingId.value = row.id
  try {
    await closeCase(row.id)
    ElMessage.success('案件已结案')
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === row.id) loadDetail(row.id)
  } catch (error) {
    // 拦截器已提示（如状态已变化）
  } finally {
    closingId.value = null
  }
}

// ---------- 删除 ----------
const deletingId = ref(null)

async function handleDelete(row) {
  deletingId.value = row.id
  try {
    await deleteCase(row.id)
    ElMessage.success('案件删除成功')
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
    const response = await exportCases(buildFilterParams())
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
    const fallback = '案件列表_' + dayjs().format('YYYYMMDDHHmmss') + '.xlsx'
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

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 18px 0 10px;
}

.section-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
}

.warn-text {
  color: var(--el-color-warning);
}

.person-table :deep(.el-form-item) {
  margin-bottom: 0;
}

.person-table :deep(.el-form-item__error) {
  position: static;
  padding-top: 2px;
}

.person-table :deep(.el-table__cell) {
  vertical-align: top;
}

:deep(.el-drawer__body) {
  padding-top: 12px;
}
</style>
