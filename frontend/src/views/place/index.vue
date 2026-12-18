<template>
  <div class="page-container">
    <SearchForm :model="query" :loading="loading" @search="handleSearch" @reset="handleReset">
      <template #default="{ collapsed }">
        <el-form-item label="场所名称" prop="name">
          <el-input v-model="query.name" placeholder="场所名称" clearable style="width: 150px" />
        </el-form-item>
        <el-form-item label="场所编号" prop="code">
          <el-input v-model="query.code" placeholder="场所编号" clearable style="width: 140px" />
        </el-form-item>
        <el-form-item label="场所类别" prop="placeType">
          <DictSelect v-model="query.placeType" type="PLACE_TYPE" placeholder="全部" style="width: 120px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="风险等级" prop="riskLevel">
          <DictSelect v-model="query.riskLevel" type="RISK_LEVEL" placeholder="全部" style="width: 110px" />
        </el-form-item>
        <el-form-item v-if="!collapsed" label="是否重点关注" prop="isKey">
          <el-select v-model="query.isKey" placeholder="全部" clearable style="width: 110px">
            <el-option label="是" :value="1" />
            <el-option label="否" :value="0" />
          </el-select>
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
        add-permi="place:add"
        :refreshing="loading"
        @add="openCreate"
        @refresh="fetchList"
      >
        <el-button v-has-permi="'place:add'" :icon="Upload" @click="openImport">导入</el-button>
      </TableToolbar>

      <el-table v-loading="loading" :data="list" row-key="id" border stripe empty-text="暂无场所数据">
        <el-table-column v-if="showCol('code')" prop="code" label="场所编号" width="140" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code || '-' }}</span></template>
        </el-table-column>
        <el-table-column v-if="showCol('name')" prop="name" label="场所名称" min-width="150" show-overflow-tooltip />
        <el-table-column v-if="showCol('placeType')" prop="placeType" label="类别" width="86" align="center">
          <template #default="{ row }"><DictTag type="PLACE_TYPE" :value="row.placeType" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('address')" prop="address" label="地址" min-width="190" show-overflow-tooltip />
        <el-table-column v-if="showCol('manager')" prop="manager" label="负责人" width="96" show-overflow-tooltip>
          <template #default="{ row }">{{ row.manager || '-' }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('phone')" prop="phone" label="联系电话" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column v-if="showCol('riskLevel')" prop="riskLevel" label="风险等级" width="90" align="center">
          <template #default="{ row }"><DictTag type="RISK_LEVEL" :value="row.riskLevel" /></template>
        </el-table-column>
        <el-table-column v-if="showCol('isKey')" prop="isKey" label="重点关注" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.isKey === 1" type="warning" size="small">是</el-tag>
            <el-tag v-else type="info" size="small" effect="plain">否</el-tag>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('alarmCount')" prop="alarmCount" label="近30天警情数" width="112" align="center">
          <template #default="{ row }">
            <span :class="{ 'alarm-count-hot': Number(row.alarmCount || 0) >= 5 }">{{ Number(row.alarmCount || 0) }}</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showCol('deptName')" prop="deptName" label="管辖部门" min-width="130" show-overflow-tooltip />
        <el-table-column label="操作" width="170" fixed="right" align="center">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button v-has-permi="'place:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <ConfirmButton
                v-has-permi="'place:delete'"
                :message="'确定删除场所「' + (row.name || row.code || '') + '」吗？若该场所已被警情或案件引用将无法删除。'"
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

    <!-- 新增 / 编辑场所 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="800px" :close-on-click-modal="false" append-to-body>
      <el-alert
        v-if="!isEdit"
        type="info"
        :closable="false"
        show-icon
        title="场所编号由系统自动生成；管辖部门不选时默认取当前登录人所在部门；风险等级默认低风险，是否重点关注默认否。"
        style="margin-bottom: 12px"
      />
      <el-form ref="formRef" v-loading="dialogLoading" :model="form" :rules="formRules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="24">
            <el-form-item label="场所名称" prop="name">
              <el-input v-model="form.name" placeholder="请输入场所名称" maxlength="100" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="场所类别" prop="placeType">
              <DictSelect v-model="form.placeType" type="PLACE_TYPE" :clearable="false" placeholder="请选择场所类别" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="风险等级" prop="riskLevel">
              <DictSelect v-model="form.riskLevel" type="RISK_LEVEL" :clearable="false" placeholder="请选择风险等级" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="详细地址" prop="address">
              <el-input v-model="form.address" placeholder="请输入详细地址" maxlength="255" show-word-limit />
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
          <el-col :span="12">
            <el-form-item label="负责人" prop="manager">
              <el-input v-model="form.manager" placeholder="选填" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model="form.phone" placeholder="选填" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否重点关注" prop="isKey">
              <el-radio-group v-model="form.isKey">
                <el-radio :value="1">是</el-radio>
                <el-radio :value="0">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio value="0">正常</el-radio>
                <el-radio value="1">停用</el-radio>
              </el-radio-group>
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

    <!-- 场所详情 -->
    <el-drawer v-model="detailVisible" title="场所详情" size="640px" append-to-body>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="场所编号">
              <span class="code-text">{{ detail.code || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="场所名称">{{ detail.name || '-' }}</el-descriptions-item>
            <el-descriptions-item label="场所类别">
              <DictTag type="PLACE_TYPE" :value="detail.placeType" />
            </el-descriptions-item>
            <el-descriptions-item label="风险等级">
              <DictTag type="RISK_LEVEL" :value="detail.riskLevel" />
            </el-descriptions-item>
            <el-descriptions-item label="是否重点关注">
              <el-tag v-if="detail.isKey === 1" type="warning" size="small">是</el-tag>
              <el-tag v-else type="info" size="small" effect="plain">否</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="detail.status === '1' ? 'info' : 'success'" size="small">{{ detail.status === '1' ? '停用' : '正常' }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="详细地址" :span="2">
              <span class="pre-wrap">{{ detail.address || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="经度">{{ detail.longitude === null || detail.longitude === undefined ? '-' : detail.longitude }}</el-descriptions-item>
            <el-descriptions-item label="纬度">{{ detail.latitude === null || detail.latitude === undefined ? '-' : detail.latitude }}</el-descriptions-item>
            <el-descriptions-item label="负责人">{{ detail.manager || '-' }}</el-descriptions-item>
            <el-descriptions-item label="联系电话">{{ detail.phone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="近30天警情数">{{ Number(detail.alarmCount || 0) }}</el-descriptions-item>
            <el-descriptions-item label="管辖部门">{{ detail.deptName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间" :span="2">{{ formatDateTime(detail.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">
              <span class="pre-wrap">{{ detail.remark || '-' }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无详情数据" />
      </div>
    </el-drawer>

    <!-- Excel 导入场所 -->
    <el-dialog v-model="importVisible" title="Excel 导入场所" width="760px" :close-on-click-modal="false" append-to-body>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="请按下方模板说明准备 Excel：第 1 行为表头，必填列为「场所名称、场所类别、详细地址」，缺少任一必填列会判定模板错误。"
        style="margin-bottom: 12px"
      />

      <el-upload
        ref="uploadRef"
        drag
        action="#"
        accept=".xlsx,.xls"
        :auto-upload="false"
        :show-file-list="false"
        :on-change="handleImportChange"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">将 Excel 文件拖到此处，或<em>点击选择文件</em></div>
        <template #tip>
          <div class="el-upload__tip">仅支持 .xlsx / .xls 文件，大小不超过 10MB；单次最多导入 5000 行数据行。</div>
        </template>
      </el-upload>

      <div v-if="importFile" class="import-file">
        <span class="text-muted">已选择文件：</span>
        <strong>{{ importFile.name }}</strong>
        <span class="text-muted">（{{ formatFileSize(importFile.size) }}）</span>
      </div>

      <div class="import-guide">
        <div class="import-guide-title">模板说明（后端按表头名称匹配列，列名请保持一致）</div>
        <el-table :data="IMPORT_GUIDE" border size="small" max-height="260">
          <el-table-column prop="column" label="列名" width="112" />
          <el-table-column label="是否必填" width="84" align="center">
            <template #default="{ row }">
              <el-tag :type="row.required ? 'danger' : 'info'" size="small" :effect="row.required ? 'dark' : 'plain'">
                {{ row.required ? '必填' : '选填' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="rule" label="填写说明" min-width="300" />
        </el-table>
        <div class="form-tip">
          <strong>必填列：场所名称、场所类别、详细地址。</strong>
          场所类别须填写字典 PLACE_TYPE 的编码（如 COMMUNITY、MALL、SCHOOL、NETBAR、HOTEL、RENTAL、OTHER）；
          风险等级可填 LOW / MEDIUM / HIGH 或 低 / 中 / 高；是否重点关注可填 是 / 否 或 1 / 0。
          场所名称在文件内及当前可见范围内不能重复；导入数据默认归属当前登录人所在部门。
        </div>
      </div>

      <div v-if="importResult" class="import-result">
        <el-alert
          :type="importResult.failCount === 0 ? 'success' : (importResult.successCount > 0 ? 'warning' : 'error')"
          :closable="false"
          show-icon
          :title="'导入完成：共 ' + importResult.total + ' 行，成功 ' + importResult.successCount + ' 行，失败 ' + importResult.failCount + ' 行'"
        />
        <el-table v-if="importResult.errors.length > 0" :data="importResult.errors" border size="small" max-height="220" style="margin-top: 10px">
          <el-table-column prop="row" label="Excel 行号" width="104" align="center" />
          <el-table-column prop="message" label="失败原因" min-width="280" />
        </el-table>
        <div class="form-tip" style="margin-top: 8px">如需继续导入，请重新选择文件后再点击「开始导入」。</div>
      </div>

      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button
          type="primary"
          :loading="importSubmitting"
          :disabled="!importFile || !!importResult"
          @click="submitImport"
        >开始导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 场所管理：对接 /places 系列接口。
// 关键约定：
// 1) 编号由号段发号器生成，新增/编辑不传 code；alarmCount 为后端统计的近 30 天警情数；
// 2) 删除时若被警情或案件引用，后端会拒绝并返回明确原因；
// 3) 导入接口 POST /places/import 为 multipart/form-data，字段名 file，权限 place:add；
//    后端要求表头必须包含「场所名称、场所类别、详细地址」，场所类别必须是 PLACE_TYPE 字典编码，
//    因此页面直接给出模板说明（未提供 xlsx 模板下载接口），并清楚标注必填列；
// 4) 导入结果 PlaceImportResultVO：{ total, successCount, failCount, errors: [{ row, message }] }，
//    row 为 Excel 行号（表头为第 1 行）；
// 5) 部门树依赖 system:dept:query，无权限时静默降级隐藏部门选择。
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Upload, UploadFilled } from '@element-plus/icons-vue'
import SearchForm from '@/components/SearchForm.vue'
import TableToolbar from '@/components/TableToolbar.vue'
import Pagination from '@/components/Pagination.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import DictSelect from '@/components/DictSelect.vue'
import DictTag from '@/components/DictTag.vue'
import {
  listPlaces,
  getPlace,
  createPlace,
  updatePlace,
  deletePlace,
  importPlaces
} from '@/api/biz/place'
import { getDeptTree } from '@/api/system/dept'
import { formatDateTime } from '@/utils/format'

defineOptions({ name: 'PlacePage' })

// 导入模板说明（与后端 PlaceImportRow / PlaceImportListener / PlaceServiceImpl 校验规则保持一致）
const IMPORT_GUIDE = [
  { column: '场所名称', required: true, rule: '必填，最长 100 字；不能与当前可见范围内已有场所重名，文件内也不能重复' },
  { column: '场所类别', required: true, rule: '必填，填写字典编码：COMMUNITY 社区 / MALL 商场 / SCHOOL 学校 / NETBAR 网吧 / HOTEL 宾馆 / RENTAL 出租屋 / OTHER 其他' },
  { column: '详细地址', required: true, rule: '必填，最长 255 字' },
  { column: '经度', required: false, rule: '选填，十进制数字，如 116.397128' },
  { column: '纬度', required: false, rule: '选填，十进制数字，如 39.916527' },
  { column: '负责人', required: false, rule: '选填，最长 50 字' },
  { column: '联系电话', required: false, rule: '选填，最长 20 字' },
  { column: '风险等级', required: false, rule: '选填，填 LOW / MEDIUM / HIGH 或 低 / 中 / 高，默认 LOW' },
  { column: '是否重点关注', required: false, rule: '选填，填 是 / 否 或 1 / 0，默认 否' },
  { column: '备注', required: false, rule: '选填，最长 500 字' }
]

// ---------- 列表查询 ----------
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  name: '',
  code: '',
  placeType: '',
  riskLevel: '',
  isKey: '',
  deptId: null
})
const list = ref([])
const total = ref(0)
const loading = ref(false)

const columns = ref([
  { prop: 'code', label: '场所编号' },
  { prop: 'name', label: '场所名称' },
  { prop: 'placeType', label: '类别' },
  { prop: 'address', label: '地址' },
  { prop: 'manager', label: '负责人' },
  { prop: 'phone', label: '联系电话' },
  { prop: 'riskLevel', label: '风险等级' },
  { prop: 'isKey', label: '重点关注' },
  { prop: 'alarmCount', label: '近30天警情数' },
  { prop: 'deptName', label: '管辖部门' }
])

function showCol(prop) {
  const col = columns.value.find((item) => item.prop === prop)
  return !col || col.visible !== false
}

function buildFilterParams() {
  return {
    name: query.name,
    code: query.code,
    placeType: query.placeType,
    riskLevel: query.riskLevel,
    isKey: query.isKey === '' || query.isKey === null || query.isKey === undefined ? undefined : query.isKey,
    deptId: query.deptId
  }
}

async function fetchList() {
  loading.value = true
  try {
    const data = await listPlaces({ pageNum: query.pageNum, pageSize: query.pageSize, ...buildFilterParams() })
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
  query.placeType = ''
  query.riskLevel = ''
  query.isKey = ''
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

function createInitialForm() {
  return {
    id: null,
    name: '',
    placeType: '',
    address: '',
    longitude: null,
    latitude: null,
    manager: '',
    phone: '',
    riskLevel: 'LOW',
    isKey: 0,
    status: '0',
    deptId: null,
    deptName: '',
    remark: ''
  }
}

const form = reactive(createInitialForm())
const isEdit = computed(() => dialogMode.value === 'edit')
const dialogTitle = computed(() => (isEdit.value ? '编辑场所' : '新增场所'))

const formRules = {
  name: [
    { required: true, message: '请输入场所名称', trigger: 'blur' },
    { max: 100, message: '场所名称长度不能超过 100', trigger: 'blur' }
  ],
  placeType: [{ required: true, message: '请选择场所类别', trigger: 'change' }],
  address: [
    { required: true, message: '请输入详细地址', trigger: 'blur' },
    { max: 255, message: '详细地址长度不能超过 255', trigger: 'blur' }
  ],
  manager: [{ max: 50, message: '负责人长度不能超过 50', trigger: 'blur' }],
  phone: [{ max: 20, message: '联系电话长度不能超过 20', trigger: 'blur' }],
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
    name: record.name || '',
    placeType: record.placeType || '',
    address: record.address || '',
    longitude: record.longitude === undefined ? null : record.longitude,
    latitude: record.latitude === undefined ? null : record.latitude,
    manager: record.manager || '',
    phone: record.phone || '',
    riskLevel: record.riskLevel || 'LOW',
    isKey: record.isKey === 1 ? 1 : 0,
    status: record.status || '0',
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
}

async function openEdit(row) {
  dialogMode.value = 'edit'
  fillFormFromRecord(row)
  dialogVisible.value = true
  clearValidateSafely(formRef.value)
  dialogLoading.value = true
  try {
    const detail = await getPlace(row.id)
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
    const payload = {
      name: trimText(form.name),
      placeType: form.placeType,
      address: trimText(form.address),
      longitude: toNumberOrNull(form.longitude),
      latitude: toNumberOrNull(form.latitude),
      manager: trimText(form.manager),
      phone: trimText(form.phone),
      riskLevel: form.riskLevel || 'LOW',
      isKey: form.isKey === 1 ? 1 : 0,
      status: form.status || '0',
      remark: trimText(form.remark)
    }
    if (form.deptId !== null && form.deptId !== undefined && form.deptId !== '') payload.deptId = form.deptId

    if (isEdit.value) {
      await updatePlace(form.id, payload)
      ElMessage.success('场所修改成功')
    } else {
      await createPlace(payload)
      ElMessage.success('场所新增成功')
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
    detail.value = await getPlace(id)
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
    await deletePlace(row.id)
    ElMessage.success('场所删除成功')
    if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
    fetchList()
    if (detailVisible.value && detail.value && detail.value.id === row.id) detailVisible.value = false
  } catch (error) {
    // 拦截器已提示（如「该场所已被警情引用，无法删除」）
  } finally {
    deletingId.value = null
  }
}

// ---------- Excel 导入 ----------
const importVisible = ref(false)
const importFile = ref(null)
const importSubmitting = ref(false)
const importResult = ref(null)
const uploadRef = ref(null)

function openImport() {
  importFile.value = null
  importResult.value = null
  importVisible.value = true
  nextTick(() => {
    if (uploadRef.value) uploadRef.value.clearFiles()
  })
}

function formatFileSize(size) {
  const bytes = Number(size || 0)
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(2) + ' MB'
}

function handleImportChange(uploadFile) {
  const raw = uploadFile && uploadFile.raw
  if (!raw) return
  const name = raw.name || ''
  if (!/\.(xlsx|xls)$/i.test(name)) {
    ElMessage.warning('仅支持 .xlsx 或 .xls 格式的 Excel 文件')
    importFile.value = null
    if (uploadRef.value) uploadRef.value.clearFiles()
    return
  }
  if (raw.size > 10 * 1024 * 1024) {
    ElMessage.warning('文件大小不能超过 10MB')
    importFile.value = null
    if (uploadRef.value) uploadRef.value.clearFiles()
    return
  }
  // 选择新文件后清空上次结果，允许重新发起导入
  importFile.value = raw
  importResult.value = null
}

async function submitImport() {
  if (!importFile.value || importSubmitting.value) return
  importSubmitting.value = true
  try {
    const data = await importPlaces(importFile.value)
    importResult.value = {
      total: Number((data && data.total) || 0),
      successCount: Number((data && data.successCount) || 0),
      failCount: Number((data && data.failCount) || 0),
      errors: Array.isArray(data && data.errors) ? data.errors : []
    }
    if (importResult.value.successCount > 0) {
      ElMessage.success('成功导入 ' + importResult.value.successCount + ' 条场所数据')
      query.pageNum = 1
      fetchList()
    } else if (importResult.value.failCount === 0) {
      ElMessage.info('文件解析完成，但没有可导入的数据行')
    } else {
      ElMessage.warning('导入完成，但所有数据行均校验失败，请查看行级错误明细')
    }
  } catch (error) {
    // 拦截器已提示（如缺少必填列、超过 5000 行、文件为空等）
  } finally {
    importSubmitting.value = false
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

.alarm-count-hot {
  font-weight: 600;
  color: var(--el-color-danger);
}

.import-file {
  margin-top: 10px;
  font-size: 13px;
  line-height: 1.6;
}

.import-guide {
  margin-top: 14px;
}

.import-guide-title {
  margin-bottom: 8px;
  font-size: 13.5px;
  font-weight: 600;
  color: #1f2d3d;
}

.import-result {
  margin-top: 14px;
}

:deep(.el-drawer__body) {
  padding-top: 12px;
}
</style>
