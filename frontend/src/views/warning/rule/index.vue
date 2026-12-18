<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="规则编码" prop="code">
          <el-input v-model="query.code" placeholder="请输入规则编码" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="规则名称" prop="name">
          <el-input v-model="query.name" placeholder="请输入规则名称" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="规则类型" prop="ruleType">
          <el-select v-model="query.ruleType" clearable placeholder="全部" style="width: 150px">
            <el-option v-for="item in RULE_TYPES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!collapsed" label="级别" prop="level">
          <DictSelect v-model="query.level" type="WARN_LEVEL" placeholder="全部" style="width: 130px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="作用范围" prop="scopeType">
          <el-select v-model="query.scopeType" clearable placeholder="全部" style="width: 150px">
            <el-option v-for="item in SCOPE_TYPES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!collapsed" label="状态" prop="isEnabled">
          <el-select v-model="query.isEnabled" clearable placeholder="全部" style="width: 120px">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
      </template>
    </SearchForm>

    <div class="table-card">
      <TableToolbar
        v-model:columns="columns"
        show-add
        add-text="新增规则"
        add-permi="warning:rule:add"
        :refreshing="loading"
        @add="openCreate"
        @refresh="fetchList"
      >
        <span class="toolbar-tip text-muted">规则保存后自动清理规则缓存并重调度 Quartz 任务，配置即生效。</span>
      </TableToolbar>

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无预警规则">
        <el-table-column v-if="showCol('code')" prop="code" label="规则编码" width="170" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('name')" prop="name" label="规则名称" min-width="190" show-overflow-tooltip>
          <template #default="{ row }">{{ formatEmpty(row.name) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('ruleType')" prop="ruleType" label="类型" width="110" align="center">
          <template #default="{ row }">{{ ruleTypeLabel(row.ruleType) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('condition')" label="触发条件" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ conditionText(row) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('scopeType')" label="作用范围" width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ scopeText(row) }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('level')" prop="level" label="级别" width="90" align="center">
          <template #default="{ row }"><DictTag type="WARN_LEVEL" :value="row.level" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('cron')" prop="cron" label="调度 Cron" width="140" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.cron }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('dedupHours')" prop="dedupHours" label="去重窗" width="84" align="center">
          <template #default="{ row }">{{ row.dedupHours }} 小时</template>
        </el-table-column>
        <el-table-column v-if="showCol('isEnabled')" label="启用" width="80" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.isEnabled === 1"
              :loading="togglingId === row.id"
              @change="(val) => handleToggle(row, val)"
            />
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('updateTime')" prop="updateTime" label="更新时间" width="164">
          <template #default="{ row }">{{ formatDateTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button v-has-permi="'warning:rule:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <ConfirmButton
                v-has-permi="'warning:rule:delete'"
                :message="'确定删除规则「' + row.name + '」吗？历史预警保留了规则快照，不会受影响。'"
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

    <!-- 新增 / 编辑规则 -->
    <el-dialog v-model="formVisible" :title="formTitle" width="760px" append-to-body :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="110px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="规则编码" prop="code">
              <el-input v-model="form.code" maxlength="32" placeholder="字母、数字、下划线，如 PLACE_RISK_7D" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规则名称" prop="name">
              <el-input v-model="form.name" maxlength="100" placeholder="请输入规则名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规则类型" prop="ruleType">
              <el-select v-model="form.ruleType" placeholder="请选择规则类型" style="width: 100%" @change="handleRuleTypeChange">
                <el-option v-for="item in RULE_TYPES" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="指标键" prop="metricKey">
              <!-- 指标必须与规则类型匹配（后端会拦截不匹配的配置），所以选项跟着类型联动 -->
              <el-select v-model="form.metricKey" placeholder="请先选择规则类型" style="width: 100%">
                <el-option v-for="item in metricOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="比较运算符" prop="compareOp">
              <el-select v-model="form.compareOp" placeholder="请选择" style="width: 100%">
                <el-option v-for="item in COMPARE_OPS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="阈值" prop="threshold">
              <el-input-number v-model="form.threshold" :min="0" :precision="2" :step="1" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="统计时间窗" prop="timeWindowHours">
              <el-input-number v-model="form.timeWindowHours" :min="1" :max="8760" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="去重窗口" prop="dedupHours">
              <el-input-number v-model="form.dedupHours" :min="1" :max="8760" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="作用范围" prop="scopeType">
              <el-select v-model="form.scopeType" style="width: 100%" @change="handleScopeTypeChange">
                <el-option v-for="item in SCOPE_TYPES" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="form.scopeType === 'DEPT'" label="指定部门" prop="scopeValue">
              <el-select v-model="form.scopeValue" filterable placeholder="请选择部门" style="width: 100%">
                <el-option v-for="dept in deptOptions" :key="dept.value" :label="dept.label" :value="dept.value" />
              </el-select>
            </el-form-item>
            <el-form-item v-else-if="form.scopeType === 'PLACE_TYPE'" label="场所类别" prop="scopeValue">
              <DictSelect v-model="form.scopeValue" type="PLACE_TYPE" placeholder="请选择场所类别" style="width: 100%" />
            </el-form-item>
            <el-form-item v-else label="范围取值">
              <span class="text-muted">全部范围无需取值</span>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预警级别" prop="level">
              <DictSelect v-model="form.level" type="WARN_LEVEL" :clearable="false" placeholder="请选择级别" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序" prop="sortOrder">
              <el-input-number v-model="form.sortOrder" :min="0" :max="9999" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="调度 Cron" prop="cron">
              <el-input v-model="form.cron" maxlength="64" placeholder="Quartz 6 段表达式，如 0 0/10 * * * ?" />
              <div class="field-tip">
                示例：<span class="code-text">0 0/10 * * * ?</span> 每 10 分钟；<span class="code-text">0 15 2 * * ?</span> 每天 02:15；
                <span class="code-text">0 0 * * * ?</span> 每小时整点。
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="规则说明" prop="description">
              <el-input v-model="form.description" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填：说明规则的业务含义" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="是否启用">
              <el-switch v-model="form.isEnabled" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 预警规则：分页查询 + 新增 / 编辑 / 删除 + 启停。
// 规则类型与指标键的对应关系、比较运算符、作用范围、级别取值都来自后端 WarnConstants 与
// WarnRuleServiceImpl 的校验集合，前端只做「减少误配」的预校验，最终以后端校验为准。
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import DictSelect from '@/components/DictSelect.vue'
import DictTag from '@/components/DictTag.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import {
  listWarnRules,
  createWarnRule,
  updateWarnRule,
  deleteWarnRule,
  toggleWarnRule
} from '@/api/biz/warning'
import { listAllDepts } from '@/api/system/dept'
import { formatDateTime, formatEmpty } from '@/utils/format'

const RULE_TYPES = [
  { value: 'PLACE_RISK', label: '场所风险' },
  { value: 'PERSON_RISK', label: '人员风险' },
  { value: 'ALARM_FREQ', label: '警情频次' },
  { value: 'ALARM_CLUSTER', label: '警情聚集' }
]

const METRIC_OPTIONS = {
  PLACE_RISK: [{ value: 'ALARM_COUNT', label: '场所警情数' }],
  PERSON_RISK: [{ value: 'SUSPECT_CASE_COUNT', label: '嫌疑人涉案案件数' }],
  ALARM_FREQ: [
    { value: 'TOTAL_ALARM_COUNT', label: '警情总数' },
    { value: 'URGENT_ALARM_COUNT', label: '紧急警情数' }
  ],
  ALARM_CLUSTER: [{ value: 'SAME_ADDRESS_ALARM_COUNT', label: '同地址警情数' }]
}

const COMPARE_OPS = [
  { value: 'GT', label: '大于 (>)' },
  { value: 'GTE', label: '大于等于 (≥)' },
  { value: 'LT', label: '小于 (<)' },
  { value: 'LTE', label: '小于等于 (≤)' },
  { value: 'EQ', label: '等于 (=)' }
]

const SCOPE_TYPES = [
  { value: 'ALL', label: '全部' },
  { value: 'DEPT', label: '指定部门' },
  { value: 'PLACE_TYPE', label: '指定场所类别' }
]

const OP_SYMBOLS = { GT: '>', GTE: '≥', LT: '<', LTE: '≤', EQ: '=' }

function labelOf(options, value) {
  const item = options.find((opt) => opt.value === value)
  return item ? item.label : value || '-'
}

function ruleTypeLabel(value) {
  return labelOf(RULE_TYPES, value)
}

function metricLabel(ruleType, metricKey) {
  return labelOf(METRIC_OPTIONS[ruleType] || [], metricKey)
}

function conditionText(row) {
  const symbol = OP_SYMBOLS[row.compareOp] || row.compareOp || ''
  return (
    metricLabel(row.ruleType, row.metricKey) +
    ' ' +
    symbol +
    ' ' +
    formatEmpty(row.threshold) +
    '（近 ' +
    formatEmpty(row.timeWindowHours) +
    ' 小时）'
  )
}

function scopeText(row) {
  const label = labelOf(SCOPE_TYPES, row.scopeType)
  return row.scopeValue ? label + '：' + row.scopeValue : label
}

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  code: '',
  name: '',
  ruleType: '',
  level: '',
  scopeType: '',
  isEnabled: undefined
})

const list = ref([])
const total = ref(0)
const loading = ref(false)
const columns = ref([
  { prop: 'code', label: '规则编码' },
  { prop: 'name', label: '规则名称' },
  { prop: 'ruleType', label: '类型' },
  { prop: 'condition', label: '触发条件' },
  { prop: 'scopeType', label: '作用范围' },
  { prop: 'level', label: '级别' },
  { prop: 'cron', label: '调度 Cron' },
  { prop: 'dedupHours', label: '去重窗' },
  { prop: 'isEnabled', label: '启用' },
  { prop: 'updateTime', label: '更新时间', visible: false }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

async function fetchList() {
  loading.value = true
  try {
    const data = await listWarnRules({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      code: query.code,
      name: query.name,
      ruleType: query.ruleType,
      level: query.level,
      scopeType: query.scopeType,
      isEnabled: query.isEnabled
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
  query.name = ''
  query.ruleType = ''
  query.level = ''
  query.scopeType = ''
  query.isEnabled = undefined
  query.pageNum = 1
  fetchList()
}

// ---------- 启停 / 删除 ----------
const togglingId = ref(null)
const deletingId = ref(null)

async function handleToggle(row, enabled) {
  togglingId.value = row.id
  try {
    await toggleWarnRule(row.id, enabled)
    ElMessage.success(enabled ? '规则已启用' : '规则已停用')
  } catch (error) {
    // 失败时重新拉列表，让开关回到后端真实状态
  } finally {
    togglingId.value = null
    fetchList()
  }
}

async function handleDelete(row) {
  deletingId.value = row.id
  try {
    await deleteWarnRule(row.id)
    ElMessage.success('规则已删除')
    fetchList()
  } catch (error) {
    // 错误提示由请求拦截器统一给出
  } finally {
    deletingId.value = null
  }
}

// ---------- 新增 / 编辑 ----------
const formVisible = ref(false)
const formRef = ref(null)
const submitting = ref(false)
const editingId = ref(null)
const deptOptions = ref([])

const form = reactive({
  code: '',
  name: '',
  ruleType: '',
  metricKey: '',
  compareOp: 'GTE',
  threshold: 1,
  timeWindowHours: 24,
  scopeType: 'ALL',
  scopeValue: '',
  level: '',
  cron: '',
  dedupHours: 24,
  isEnabled: true,
  sortOrder: 0,
  description: '',
  remark: ''
})

const formTitle = computed(() => (editingId.value ? '编辑预警规则' : '新增预警规则'))
const metricOptions = computed(() => METRIC_OPTIONS[form.ruleType] || [])

const formRules = {
  code: [
    { required: true, message: '请输入规则编码', trigger: 'blur' },
    { max: 32, message: '规则编码长度不能超过 32', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]+$/, message: '只能包含字母、数字和下划线', trigger: 'blur' }
  ],
  name: [
    { required: true, message: '请输入规则名称', trigger: 'blur' },
    { max: 100, message: '规则名称长度不能超过 100', trigger: 'blur' }
  ],
  ruleType: [{ required: true, message: '请选择规则类型', trigger: 'change' }],
  metricKey: [{ required: true, message: '请选择指标键', trigger: 'change' }],
  compareOp: [{ required: true, message: '请选择比较运算符', trigger: 'change' }],
  threshold: [{ required: true, message: '请输入阈值', trigger: 'change' }],
  timeWindowHours: [{ required: true, message: '请输入统计时间窗（小时）', trigger: 'change' }],
  dedupHours: [{ required: true, message: '请输入去重窗口（小时）', trigger: 'change' }],
  scopeType: [{ required: true, message: '请选择作用范围', trigger: 'change' }],
  scopeValue: [{ required: true, message: '请选择作用范围取值', trigger: 'change' }],
  level: [{ required: true, message: '请选择预警级别', trigger: 'change' }],
  cron: [
    { required: true, message: '请输入 Cron 表达式', trigger: 'blur' },
    { max: 64, message: 'Cron 表达式长度不能超过 64', trigger: 'blur' }
  ],
  description: [{ max: 500, message: '规则说明长度不能超过 500', trigger: 'blur' }],
  remark: [{ max: 500, message: '备注长度不能超过 500', trigger: 'blur' }]
}

function resetForm() {
  form.code = ''
  form.name = ''
  form.ruleType = ''
  form.metricKey = ''
  form.compareOp = 'GTE'
  form.threshold = 1
  form.timeWindowHours = 24
  form.scopeType = 'ALL'
  form.scopeValue = ''
  form.level = ''
  form.cron = ''
  form.dedupHours = 24
  form.isEnabled = true
  form.sortOrder = 0
  form.description = ''
  form.remark = ''
}

function handleRuleTypeChange() {
  // 换类型后原来的指标键通常不再合法，直接清空让用户重选
  form.metricKey = ''
}

function handleScopeTypeChange() {
  form.scopeValue = ''
}

function openCreate() {
  editingId.value = null
  resetForm()
  formVisible.value = true
  nextTick(() => {
    if (formRef.value) formRef.value.clearValidate()
  })
}

function openEdit(row) {
  editingId.value = row.id
  form.code = row.code || ''
  form.name = row.name || ''
  form.ruleType = row.ruleType || ''
  form.metricKey = row.metricKey || ''
  form.compareOp = row.compareOp || 'GTE'
  form.threshold = Number(row.threshold)
  form.timeWindowHours = row.timeWindowHours
  form.scopeType = row.scopeType || 'ALL'
  form.scopeValue = row.scopeValue == null ? '' : String(row.scopeValue)
  form.level = row.level || ''
  form.cron = row.cron || ''
  form.dedupHours = row.dedupHours
  form.isEnabled = row.isEnabled === 1
  form.sortOrder = row.sortOrder == null ? 0 : row.sortOrder
  form.description = row.description || ''
  form.remark = row.remark || ''
  formVisible.value = true
  nextTick(() => {
    if (formRef.value) formRef.value.clearValidate()
  })
}

async function submitForm() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (error) {
    return
  }
  // scopeValue 后端要求字符串（DEPT 时是数字部门 ID），这里统一转字符串，ALL 时不传
  const payload = {
    code: form.code,
    name: form.name,
    ruleType: form.ruleType,
    metricKey: form.metricKey,
    compareOp: form.compareOp,
    threshold: form.threshold,
    timeWindowHours: form.timeWindowHours,
    scopeType: form.scopeType,
    level: form.level,
    cron: form.cron,
    dedupHours: form.dedupHours,
    isEnabled: form.isEnabled ? 1 : 0,
    sortOrder: form.sortOrder,
    description: form.description,
    remark: form.remark
  }
  if (form.scopeType !== 'ALL' && form.scopeValue !== '') {
    payload.scopeValue = String(form.scopeValue)
  }
  submitting.value = true
  try {
    if (editingId.value) {
      await updateWarnRule(editingId.value, payload)
      ElMessage.success('规则已更新')
    } else {
      await createWarnRule(payload)
      ElMessage.success('规则已创建')
    }
    formVisible.value = false
    fetchList()
  } catch (error) {
    // 编码冲突、Cron 非法等业务错误由拦截器提示，弹窗保持打开便于修改
  } finally {
    submitting.value = false
  }
}

// 部门选项只在需要时加载一次；没有部门查询权限时留空，DEPT 范围由用户改用其他方式配置
function flattenDepts(nodes, result) {
  ;(nodes || []).forEach((node) => {
    result.push({ label: node.name, value: String(node.id) })
    if (node.children && node.children.length) flattenDepts(node.children, result)
  })
  return result
}

onMounted(async () => {
  fetchList()
  try {
    const depts = await listAllDepts({ silentError: true })
    deptOptions.value = flattenDepts(Array.isArray(depts) ? depts : [], [])
  } catch (error) {
    deptOptions.value = []
  }
})
</script>

<style scoped>
.field-tip {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: #8a97a8;
}
</style>
