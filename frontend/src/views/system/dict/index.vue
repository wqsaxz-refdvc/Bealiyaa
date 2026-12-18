<template>
  <div class="dict-layout">
    <!-- 左侧：字典类型（分页 + 点击行联动右侧字典项） -->
    <section class="table-card dict-types">
      <div class="table-card-header">
        <div class="table-card-title">
          <span>字典类型</span>
          <span class="count-chip">共 {{ typesTotal }} 类</span>
        </div>
        <el-button v-has-permi="'system:dict:add'" type="primary" :icon="Plus" @click="openTypeCreate">新增类型</el-button>
      </div>

      <div class="type-search">
        <el-input
          v-model="typeQuery.keyword"
          placeholder="名称 / 编码"
          clearable
          :prefix-icon="Search"
          style="width: 150px"
          @keyup.enter="handleTypeSearch"
        />
        <el-select v-model="typeQuery.status" placeholder="状态" clearable style="width: 96px" @change="handleTypeSearch">
          <el-option v-for="opt in STATUS_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleTypeSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleTypeReset">重置</el-button>
      </div>

      <el-table
        ref="typeTableRef"
        v-loading="typesLoading"
        :data="types"
        row-key="id"
        highlight-current-row
        border
        empty-text="暂无字典类型"
        class="clickable-table"
        @current-change="handleTypeCurrentChange"
      >
        <el-table-column prop="name" label="字典名称" min-width="100" show-overflow-tooltip />
        <el-table-column prop="code" label="字典编码" min-width="118" show-overflow-tooltip>
          <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="66" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="row.status === '0' ? 'success' : 'info'">
              {{ row.status === '0' ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="108" align="center">
          <template #default="{ row }">
            <div class="table-actions" @click.stop>
              <el-button v-has-permi="'system:dict:edit'" link type="primary" @click="openTypeEdit(row)">编辑</el-button>
              <ConfirmButton
                v-has-permi="'system:dict:delete'"
                :message="'确定删除字典类型「' + row.name + '」吗？类型下存在字典项时无法删除。'"
                :loading="deletingTypeId === row.id"
                @confirm="handleTypeDelete(row)"
              >删除</ConfirmButton>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <Pagination
        v-model:page-num="typeQuery.pageNum"
        v-model:page-size="typeQuery.pageSize"
        :total="typesTotal"
        layout="total, prev, pager, next"
        @change="() => fetchTypes()"
      />
    </section>

    <!-- 右侧：当前字典类型的字典项 -->
    <section class="table-card dict-items">
      <template v-if="selectedType">
        <div class="table-card-header">
          <div class="table-card-title items-title">
            <span>字典项</span>
            <el-tag size="small" effect="plain">{{ selectedType.code }}</el-tag>
            <span class="items-sub">{{ selectedType.name }} · 共 {{ items.length }} 项</span>
          </div>
          <div class="item-actions">
            <el-button v-has-permi="'system:dict:add'" type="primary" :icon="Plus" @click="openItemCreate">新增字典项</el-button>
            <el-tooltip content="刷新字典项" placement="top">
              <el-button circle :icon="Refresh" :loading="itemsLoading" @click="loadItems(selectedType.id)" />
            </el-tooltip>
          </div>
        </div>

        <el-table v-loading="itemsLoading" :data="items" row-key="id" border stripe empty-text="该字典类型下暂无字典项">
          <el-table-column prop="name" label="字典项名称" min-width="100" show-overflow-tooltip />
          <el-table-column prop="code" label="字典编码" min-width="112" show-overflow-tooltip>
            <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
          </el-table-column>
          <el-table-column prop="value" label="字典值" min-width="96" show-overflow-tooltip>
            <template #default="{ row }">{{ formatEmpty(row.value) }}</template>
          </el-table-column>
          <el-table-column prop="sortOrder" label="排序" width="58" align="center" />
          <el-table-column prop="status" label="状态" width="68" align="center">
            <template #default="{ row }">
              <el-tag size="small" effect="plain" :type="row.status === '0' ? 'success' : 'info'">
                {{ row.status === '0' ? '正常' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="108" align="center">
            <template #default="{ row }">
              <div class="table-actions">
                <el-button v-has-permi="'system:dict:edit'" link type="primary" @click="openItemEdit(row)">编辑</el-button>
                <ConfirmButton
                  v-has-permi="'system:dict:delete'"
                  :message="'确定删除字典项「' + row.name + '」吗？删除后使用该字典的下拉框与标签将不再显示此项。'"
                  :loading="deletingItemId === row.id"
                  @confirm="handleItemDelete(row)"
                >删除</ConfirmButton>
              </div>
            </template>
          </el-table-column>
        </el-table>

        <div class="items-foot-tip">
          字典项变更后已同步清理前端字典缓存；后端会同时清理 Redis 缓存（/system/dict/data/{typeCode}）。
        </div>
      </template>

      <el-empty v-else :description="typesLoading ? '正在加载字典类型...' : '请先在左侧选择或新增一个字典类型'" :image-size="92" />
    </section>

    <!-- 字典类型新增 / 编辑 -->
    <el-dialog v-model="typeDialogVisible" :title="typeDialogTitle" width="520px" :close-on-click-modal="false" append-to-body>
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="88px">
        <el-form-item label="字典名称" prop="name">
          <el-input v-model="typeForm.name" placeholder="如 警情类型" maxlength="100" />
        </el-form-item>
        <el-form-item label="字典编码" prop="code">
          <el-input v-model="typeForm.code" placeholder="建议大写字母+下划线，如 ALARM_TYPE" maxlength="64" />
          <div class="form-tip">业务代码通过该编码读取字典（GET /system/dict/data/{typeCode}），创建后请谨慎修改。</div>
        </el-form-item>
        <el-form-item label="排序号" prop="sortOrder">
          <el-input-number v-model="typeForm.sortOrder" :min="0" :max="9999" controls-position="right" style="width: 160px" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="typeForm.status">
            <el-radio v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="typeForm.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="typeSubmitting" @click="submitTypeForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 字典项新增 / 编辑 -->
    <el-dialog v-model="itemDialogVisible" :title="itemDialogTitle" width="560px" :close-on-click-modal="false" append-to-body>
      <div v-if="selectedType" class="dialog-target">
        <span class="text-muted">所属字典类型：</span>
        <strong>{{ selectedType.name }}</strong>
        <el-tag size="small" effect="plain" style="margin-left: 6px">{{ selectedType.code }}</el-tag>
      </div>
      <el-form ref="itemFormRef" :model="itemForm" :rules="itemRules" label-width="94px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="字典项名称" prop="name">
              <el-input v-model="itemForm.name" placeholder="中文展示名，如 治安" maxlength="100" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="字典项编码" prop="code">
              <el-input v-model="itemForm.code" placeholder="如 SECURITY / MALE" maxlength="64" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="字典值" prop="value">
              <el-input v-model="itemForm.value" placeholder="选填，如 0/1/2 或展示值" maxlength="255" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序号" prop="sortOrder">
              <el-input-number v-model="itemForm.sortOrder" :min="0" :max="9999" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="itemForm.status">
                <el-radio v-for="opt in STATUS_OPTIONS" :key="opt.value" :value="opt.value">{{ opt.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="itemForm.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <div class="form-tip" style="margin: -4px 0 0 94px">
        业务表按规范存储英文编码 code（如 SECURITY / HIGH）；GENDER 等值字典存储 value（0/1/2）。
      </div>
      <template #footer>
        <el-button @click="itemDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="itemSubmitting" @click="submitItemForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
// 数据字典：左侧字典类型分页列表，右侧维护选中类型的字典项，点击行左右联动。
// 接口：
//   类型：GET /system/dict/types、POST /system/dict/types、PUT /system/dict/types/{id}、DELETE /system/dict/types/{id}
//   字典项：GET /system/dict/types/{id}/items、POST /system/dict/items、PUT /system/dict/items/{id}、DELETE /system/dict/items/{id}
// 注意：
// 1) 写操作后调用 dictStore.clearDictCache() 清空前端缓存，后端同时会清理 Redis 中该字典编码的缓存；
// 2) 删除字典类型时若仍有字典项，后端会拒绝，前端保留提示由后端返回；
// 3) 字典项排序号新增时默认取当前最大排序 + 1，方便连续录入。
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import Pagination from '@/components/Pagination.vue'
import ConfirmButton from '@/components/ConfirmButton.vue'
import {
  listDictTypes,
  getDictItemsByTypeId,
  createDictType,
  updateDictType,
  deleteDictType,
  createDictItem,
  updateDictItem,
  deleteDictItem
} from '@/api/system/dict'
import { useDictStore } from '@/stores/dict'
import { formatEmpty } from '@/utils/format'
import { STATUS_OPTIONS } from '@/utils/constants'

const dictStore = useDictStore()

function trimText(value) {
  return (value || '').trim()
}

// ---------- 字典类型列表 ----------
const typeQuery = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '' })
const types = ref([])
const typesTotal = ref(0)
const typesLoading = ref(false)
const typeTableRef = ref(null)
const selectedType = ref(null)

const items = ref([])
const itemsLoading = ref(false)
let itemsRequestSeq = 0

async function loadItems(typeId) {
  if (!typeId) {
    items.value = []
    return
  }
  const seq = ++itemsRequestSeq
  itemsLoading.value = true
  try {
    const data = await getDictItemsByTypeId(typeId)
    if (seq !== itemsRequestSeq) return
    items.value = Array.isArray(data) ? data : []
  } catch (error) {
    if (seq === itemsRequestSeq) items.value = []
  } finally {
    if (seq === itemsRequestSeq) itemsLoading.value = false
  }
}

function handleTypeCurrentChange(row) {
  if (!row) return
  // setCurrentRow 回显也会触发该事件，与主动点击保持幂等，避免重复请求字典项
  if (selectedType.value && selectedType.value.id === row.id) return
  selectedType.value = row
  loadItems(row.id)
}

async function fetchTypes(preferId) {
  typesLoading.value = true
  try {
    const data = await listDictTypes({
      pageNum: typeQuery.pageNum,
      pageSize: typeQuery.pageSize,
      keyword: typeQuery.keyword,
      status: typeQuery.status
    })
    types.value = Array.isArray(data && data.records) ? data.records : []
    typesTotal.value = Number((data && data.total) || 0)

    const wantedId = preferId !== undefined && preferId !== null ? preferId : (selectedType.value ? selectedType.value.id : null)
    let next = wantedId ? types.value.find((item) => item.id === wantedId) : null
    if (!next) next = types.value[0] || null

    if (next) {
      selectedType.value = next
      await nextTick()
      if (typeTableRef.value) typeTableRef.value.setCurrentRow(next)
      await loadItems(next.id)
    } else {
      selectedType.value = null
      items.value = []
      if (typeTableRef.value) typeTableRef.value.setCurrentRow(null)
    }
  } catch (error) {
    types.value = []
    typesTotal.value = 0
    selectedType.value = null
    items.value = []
  } finally {
    typesLoading.value = false
  }
}

function handleTypeSearch() {
  typeQuery.pageNum = 1
  fetchTypes()
}

function handleTypeReset() {
  typeQuery.keyword = ''
  typeQuery.status = ''
  typeQuery.pageNum = 1
  fetchTypes()
}

// ---------- 字典类型新增 / 编辑 ----------
const typeDialogVisible = ref(false)
const typeDialogMode = ref('create')
const typeSubmitting = ref(false)
const typeFormRef = ref(null)

function createTypeInitialForm() {
  return { id: null, code: '', name: '', sortOrder: 0, status: '0', remark: '' }
}

const typeForm = reactive(createTypeInitialForm())
const isTypeEdit = computed(() => typeDialogMode.value === 'edit')
const typeDialogTitle = computed(() => (isTypeEdit.value ? '编辑字典类型' : '新增字典类型'))

const typeRules = {
  code: [{ required: true, message: '请输入字典编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入字典名称', trigger: 'blur' }],
  sortOrder: [{ required: true, type: 'number', message: '请输入排序号', trigger: 'change' }]
}

function clearValidateSafely(instance) {
  nextTick(() => {
    if (instance) instance.clearValidate()
  })
}

function openTypeCreate() {
  typeDialogMode.value = 'create'
  Object.assign(typeForm, createTypeInitialForm(), {
    sortOrder: Number(typesTotal.value || 0) + 1
  })
  typeDialogVisible.value = true
  clearValidateSafely(typeFormRef.value)
}

function openTypeEdit(row) {
  typeDialogMode.value = 'edit'
  Object.assign(typeForm, {
    id: row.id,
    code: row.code || '',
    name: row.name || '',
    sortOrder: row.sortOrder === null || row.sortOrder === undefined ? 0 : row.sortOrder,
    status: row.status || '0',
    remark: row.remark || ''
  })
  typeDialogVisible.value = true
  clearValidateSafely(typeFormRef.value)
}

async function submitTypeForm() {
  if (!typeFormRef.value || typeSubmitting.value) return
  try {
    await typeFormRef.value.validate()
  } catch (error) {
    return
  }
  typeSubmitting.value = true
  try {
    const payload = {
      code: trimText(typeForm.code),
      name: trimText(typeForm.name),
      sortOrder: typeForm.sortOrder === null || typeForm.sortOrder === undefined ? 0 : typeForm.sortOrder,
      status: typeForm.status || '0',
      remark: trimText(typeForm.remark)
    }
    let targetId = typeForm.id
    if (isTypeEdit.value) {
      await updateDictType(typeForm.id, payload)
      ElMessage.success('字典类型修改成功')
    } else {
      targetId = await createDictType(payload)
      ElMessage.success('字典类型新增成功')
      typeQuery.pageNum = 1
    }
    dictStore.clearDictCache()
    typeDialogVisible.value = false
    await fetchTypes(targetId)
  } catch (error) {
    // 拦截器已提示
  } finally {
    typeSubmitting.value = false
  }
}

// ---------- 字典类型删除 ----------
const deletingTypeId = ref(null)

async function handleTypeDelete(row) {
  deletingTypeId.value = row.id
  try {
    await deleteDictType(row.id)
    ElMessage.success('字典类型删除成功')
    dictStore.clearDictCache()
    await fetchTypes()
  } catch (error) {
    // 拦截器已提示（类型下存在字典项时后端返回 400）
  } finally {
    deletingTypeId.value = null
  }
}

// ---------- 字典项新增 / 编辑 ----------
const itemDialogVisible = ref(false)
const itemDialogMode = ref('create')
const itemSubmitting = ref(false)
const itemFormRef = ref(null)
const deletingItemId = ref(null)

function createItemInitialForm() {
  return { id: null, dictTypeId: null, code: '', name: '', value: '', sortOrder: 0, status: '0', remark: '' }
}

const itemForm = reactive(createItemInitialForm())
const isItemEdit = computed(() => itemDialogMode.value === 'edit')
const itemDialogTitle = computed(() => (isItemEdit.value ? '编辑字典项' : '新增字典项'))

const itemRules = {
  name: [{ required: true, message: '请输入字典项名称', trigger: 'blur' }],
  code: [{ required: true, message: '请输入字典项编码', trigger: 'blur' }],
  sortOrder: [{ required: true, type: 'number', message: '请输入排序号', trigger: 'change' }]
}

function nextItemSortOrder() {
  const max = items.value.reduce((acc, item) => Math.max(acc, Number(item.sortOrder) || 0), 0)
  return max + 1
}

function openItemCreate() {
  if (!selectedType.value) {
    ElMessage.warning('请先选择字典类型')
    return
  }
  itemDialogMode.value = 'create'
  Object.assign(itemForm, createItemInitialForm(), {
    dictTypeId: selectedType.value.id,
    sortOrder: nextItemSortOrder()
  })
  itemDialogVisible.value = true
  clearValidateSafely(itemFormRef.value)
}

function openItemEdit(row) {
  itemDialogMode.value = 'edit'
  Object.assign(itemForm, {
    id: row.id,
    dictTypeId: row.dictTypeId || (selectedType.value && selectedType.value.id),
    code: row.code || '',
    name: row.name || '',
    value: row.value || '',
    sortOrder: row.sortOrder === null || row.sortOrder === undefined ? 0 : row.sortOrder,
    status: row.status || '0',
    remark: row.remark || ''
  })
  itemDialogVisible.value = true
  clearValidateSafely(itemFormRef.value)
}

async function submitItemForm() {
  if (!itemFormRef.value || itemSubmitting.value) return
  try {
    await itemFormRef.value.validate()
  } catch (error) {
    return
  }
  itemSubmitting.value = true
  try {
    const payload = {
      dictTypeId: itemForm.dictTypeId,
      code: trimText(itemForm.code),
      name: trimText(itemForm.name),
      value: trimText(itemForm.value),
      sortOrder: itemForm.sortOrder === null || itemForm.sortOrder === undefined ? 0 : itemForm.sortOrder,
      status: itemForm.status || '0',
      remark: trimText(itemForm.remark)
    }
    if (isItemEdit.value) {
      await updateDictItem(itemForm.id, payload)
      ElMessage.success('字典项修改成功')
    } else {
      await createDictItem(payload)
      ElMessage.success('字典项新增成功')
    }
    dictStore.clearDictCache()
    itemDialogVisible.value = false
    if (selectedType.value) await loadItems(selectedType.value.id)
  } catch (error) {
    // 拦截器已提示
  } finally {
    itemSubmitting.value = false
  }
}

async function handleItemDelete(row) {
  deletingItemId.value = row.id
  try {
    await deleteDictItem(row.id)
    ElMessage.success('字典项删除成功')
    dictStore.clearDictCache()
    if (selectedType.value) await loadItems(selectedType.value.id)
  } catch (error) {
    // 拦截器已提示
  } finally {
    deletingItemId.value = null
  }
}

onMounted(() => {
  fetchTypes()
})
</script>

<style scoped>
.dict-layout {
  display: grid;
  grid-template-columns: minmax(390px, 0.9fr) minmax(0, 1.25fr);
  gap: 12px;
  align-items: start;
}

.dict-types,
.dict-items {
  min-width: 0;
}

.count-chip {
  padding: 1px 8px;
  font-size: 12px;
  font-weight: 400;
  color: #6b7a8f;
  background: #f3f6fa;
  border-radius: 10px;
}

.type-search {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.type-search :deep(.el-button + .el-button) {
  margin-left: 0;
}

.clickable-table :deep(.el-table__row) {
  cursor: pointer;
}

.clickable-table :deep(.el-table__body tr.current-row > td.el-table__cell) {
  background: #eef4ff;
}

.items-title {
  flex-wrap: wrap;
  min-width: 0;
}

.items-sub {
  font-size: 12.5px;
  font-weight: 400;
  color: #8a97a8;
}

.item-actions {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 8px;
}

.items-foot-tip {
  margin-top: 12px;
  font-size: 12px;
  line-height: 1.6;
  color: #8a97a8;
}

.dict-items :deep(.el-empty) {
  padding: 70px 0;
}

.dialog-target {
  padding: 8px 12px;
  margin-bottom: 16px;
  font-size: 13.5px;
  background: #f5f8fc;
  border-radius: 7px;
}

@media (max-width: 1200px) {
  .dict-layout {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
