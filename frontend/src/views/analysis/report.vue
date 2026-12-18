<template>
  <div class="page-container">
    <div class="filter-card">
      <el-form :model="filters" inline @submit.prevent="loadReport">
        <el-form-item label="统计区间">
          <el-date-picker
            v-model="filters.range"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 300px"
          />
        </el-form-item>
        <el-form-item label="趋势粒度">
          <el-select v-model="filters.granularity" style="width: 130px">
            <el-option value="DAY" label="按日" />
            <el-option value="WEEK" label="按周" />
            <el-option value="MONTH" label="按月" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" native-type="submit" :loading="loading">查询</el-button>
          <el-button :disabled="loading" @click="handleReset">重置</el-button>
          <el-button v-has-permi="'analysis:report:export'" :disabled="!overview || loading" @click="handleExport">导出 Excel</el-button>
        </el-form-item>
      </el-form>
      <div class="filter-tip text-muted">
        区间为左闭右开；后端会按数据范围过滤，导出内容与页面所见一致。
      </div>
    </div>

    <el-empty v-if="!overview && !loading" description="暂无报表数据，请选择区间后查询" />

    <template v-if="overview">
      <!-- 关键指标 -->
      <div class="kpi-grid">
        <div class="kpi-card">
          <div class="kpi-title">警情</div>
          <div class="kpi-main">{{ formatNumber(overview.alarmTotal) }} <span class="kpi-unit">起</span></div>
          <div class="kpi-sub">待处理 {{ formatNumber(overview.pendingAlarms) }} · 已结案 {{ formatNumber(overview.closedAlarms) }}</div>
          <div class="kpi-rate">结案率 <strong>{{ rateText(overview.alarmClosedRate) }}</strong></div>
        </div>
        <div class="kpi-card">
          <div class="kpi-title">案件</div>
          <div class="kpi-main">{{ formatNumber(overview.caseTotal) }} <span class="kpi-unit">件</span></div>
          <div class="kpi-sub">已结案 {{ formatNumber(overview.caseClosed) }}</div>
          <div class="kpi-rate">结案率 <strong>{{ rateText(overview.caseClosureRate) }}</strong></div>
        </div>
        <div class="kpi-card">
          <div class="kpi-title">预警</div>
          <div class="kpi-main">{{ formatNumber(overview.warningTotal) }} <span class="kpi-unit">条</span></div>
          <div class="kpi-sub">已解决 {{ formatNumber(overview.warningResolved) }}</div>
          <div class="kpi-rate">解决率 <strong>{{ rateText(overview.warningResolveRate) }}</strong></div>
        </div>
        <div class="kpi-card">
          <div class="kpi-title">预警处置效率</div>
          <div class="kpi-main">{{ minutesText(efficiency.avgResponseMinutes) }}</div>
          <div class="kpi-sub">平均响应时长 · 平均解决 {{ minutesText(efficiency.avgResolveMinutes) }}</div>
          <div class="kpi-rate">未解决 <strong>{{ formatNumber(efficiency.pending) }}</strong> 条</div>
        </div>
      </div>

      <div class="chart-grid">
        <div class="chart-card chart-wide">
          <div class="chart-head"><span class="section-title">警情趋势（{{ granularityLabel }}）</span></div>
          <div ref="trendRef" class="chart-body"></div>
        </div>
        <div class="chart-card">
          <div class="chart-head"><span class="section-title">警情类型分布</span></div>
          <div ref="typeRef" class="chart-body"></div>
        </div>
        <div class="chart-card">
          <div class="chart-head"><span class="section-title">高频报警时段</span></div>
          <div ref="hourRef" class="chart-body"></div>
        </div>
      </div>

      <!-- 交叉统计与明细表 -->
      <div class="chart-card">
        <div class="chart-head"><span class="section-title">警情类型 × 部门交叉统计</span></div>
        <el-table :data="crossTable.rows" border size="small" empty-text="区间内没有警情">
          <el-table-column label="警情类型" prop="alarmType" width="140" fixed="left">
            <template #default="{ row }"><DictTag type="ALARM_TYPE" :value="row.alarmType" /></template>
          </el-table-column>
          <el-table-column
            v-for="dept in crossTable.deptNames"
            :key="dept"
            :label="dept"
            min-width="110"
            align="center"
          >
            <template #default="{ row }">{{ formatNumber(row.cells[dept] || 0) }}</template>
          </el-table-column>
          <el-table-column label="合计" width="100" align="center" fixed="right">
            <template #default="{ row }"><strong>{{ formatNumber(row.total) }}</strong></template>
          </el-table-column>
        </el-table>
      </div>

      <div class="chart-grid">
        <div class="chart-card">
          <div class="chart-head"><span class="section-title">案件类型与结案率</span></div>
          <el-table :data="overview.caseTypeStats || []" border size="small" empty-text="区间内没有案件">
            <el-table-column label="案件类型" min-width="120">
              <template #default="{ row }"><DictTag type="CASE_TYPE" :value="row.caseType" /></template>
            </el-table-column>
            <el-table-column label="总数" prop="total" width="90" align="center" />
            <el-table-column label="已结案" prop="closed" width="90" align="center" />
            <el-table-column label="结案率" width="110" align="center">
              <template #default="{ row }">{{ rateText(row.closureRate) }}</template>
            </el-table-column>
          </el-table>
        </div>

        <div class="chart-card">
          <div class="chart-head"><span class="section-title">场所警情排行 Top 10</span></div>
          <el-table :data="overview.placeAlarmRank || []" border size="small" empty-text="区间内没有场所警情">
            <el-table-column label="场所" prop="placeName" min-width="150" show-overflow-tooltip />
            <el-table-column label="类别" width="100" align="center">
              <template #default="{ row }"><DictTag type="PLACE_TYPE" :value="row.placeType" /></template>
            </el-table-column>
            <el-table-column label="风险" width="90" align="center">
              <template #default="{ row }"><DictTag type="RISK_LEVEL" :value="row.riskLevel" /></template>
            </el-table-column>
            <el-table-column label="警情数" prop="alarmCount" width="90" align="center" />
          </el-table>
        </div>
      </div>

      <div class="chart-card">
        <div class="chart-head"><span class="section-title">预警处置效率（按级别）</span></div>
        <el-table :data="efficiency.byLevel || []" border size="small" empty-text="区间内没有预警">
          <el-table-column label="级别" width="120" align="center">
            <template #default="{ row }"><DictTag type="WARN_LEVEL" :value="row.level" /></template>
          </el-table-column>
          <el-table-column label="预警数" prop="total" width="100" align="center" />
          <el-table-column label="已解决" prop="resolved" width="100" align="center" />
          <el-table-column label="平均响应（分钟）" min-width="150" align="center">
            <template #default="{ row }">{{ minutesText(row.avgResponseMinutes) }}</template>
          </el-table-column>
          <el-table-column label="平均解决（分钟）" min-width="150" align="center">
            <template #default="{ row }">{{ minutesText(row.avgResolveMinutes) }}</template>
          </el-table-column>
        </el-table>
      </div>
    </template>
  </div>
</template>

<script setup>
// 报表中心：一次请求拿到区间内的警情 / 案件 / 预警关键指标与拆解数据，再在页面拼成图表与交叉表。
// 导出用 SheetJS 在浏览器侧生成 xlsx：报表数据量小（Top 10、聚合结果），不需要走后端流式导出，
// 也避免为导出再引入一套权限与审计逻辑。
import { computed, onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import * as XLSX from 'xlsx'
import { ElMessage } from 'element-plus'
import { useChart } from '@/composables/useChart'
import { useDictStore } from '@/stores/dict'
import { getDictLabel } from '@/utils/dict'
import { getReportOverview } from '@/api/biz/analysis'
import DictTag from '@/components/DictTag.vue'
import { formatDateTime, formatNumber } from '@/utils/format'

const dictStore = useDictStore()
const loading = ref(false)
const overview = ref(null)

const filters = reactive({
  range: [dayjs().subtract(29, 'day').format('YYYY-MM-DD'), dayjs().format('YYYY-MM-DD')],
  granularity: 'DAY'
})

const trendRef = ref(null)
const typeRef = ref(null)
const hourRef = ref(null)
const trendChart = useChart(trendRef)
const typeChart = useChart(typeRef)
const hourChart = useChart(hourRef)

const GRANULARITY_LABELS = { DAY: '按日', WEEK: '按周', MONTH: '按月' }
const granularityLabel = computed(() => GRANULARITY_LABELS[filters.granularity] || '')

const efficiency = computed(() => (overview.value && overview.value.warningEfficiency) || {})

function rateText(value) {
  if (value === null || value === undefined || value === '') return '-'
  return Number(value).toFixed(2) + '%'
}

function minutesText(value) {
  if (value === null || value === undefined || value === '') return '-'
  return Number(value).toFixed(1) + ' 分钟'
}

// 后端给的是「类型 × 部门」的行列表，这里按部门做列拼成交叉表，便于横向对比
const crossTable = computed(() => {
  const rows = (overview.value && overview.value.alarmTypeDeptCross) || []
  const deptNames = []
  const typeMap = new Map()
  rows.forEach((row) => {
    const dept = row.deptName || '未分配'
    if (!deptNames.includes(dept)) deptNames.push(dept)
    if (!typeMap.has(row.alarmType)) {
      typeMap.set(row.alarmType, { alarmType: row.alarmType, total: 0, cells: {} })
    }
    const entry = typeMap.get(row.alarmType)
    const count = Number(row.count || 0)
    entry.cells[dept] = (entry.cells[dept] || 0) + count
    entry.total += count
  })
  return { deptNames, rows: Array.from(typeMap.values()) }
})

function queryParams() {
  const range = Array.isArray(filters.range) ? filters.range : []
  return {
    beginTime: range[0] ? dayjs(range[0]).startOf('day').format('YYYY-MM-DDTHH:mm:ss') : undefined,
    endTime: range[1] ? dayjs(range[1]).endOf('day').format('YYYY-MM-DDTHH:mm:ss') : undefined,
    granularity: filters.granularity
  }
}

function renderCharts() {
  const data = overview.value
  if (!data) return
  const trend = data.alarmTrend || []
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 44, right: 20, top: 24, bottom: 40 },
    xAxis: { type: 'category', data: trend.map((item) => item.date), boundaryGap: false },
    yAxis: { type: 'value' },
    series: [
      {
        type: 'line',
        smooth: true,
        areaStyle: { opacity: 0.12 },
        data: trend.map((item) => Number(item.count || 0))
      }
    ]
  })

  const alarmTypes = dictStore.getCached('ALARM_TYPE')
  typeChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}：{c}（{d}%）' },
    legend: { bottom: 0, type: 'scroll' },
    series: [
      {
        type: 'pie',
        radius: ['42%', '68%'],
        center: ['50%', '45%'],
        itemStyle: { borderRadius: 4, borderColor: '#fff', borderWidth: 2 },
        label: { formatter: '{b}\n{d}%' },
        data: (data.alarmTypeDist || []).map((item) => ({
          name: getDictLabel(alarmTypes, item.name),
          value: Number(item.value || 0)
        }))
      }
    ]
  })

  const hours = data.alarmPeakHours || []
  hourChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 40, right: 16, top: 24, bottom: 40 },
    xAxis: { type: 'category', data: hours.map((item) => item.name) },
    yAxis: { type: 'value' },
    series: [
      {
        type: 'bar',
        barMaxWidth: 20,
        itemStyle: { borderRadius: [4, 4, 0, 0] },
        data: hours.map((item) => Number(item.value || 0))
      }
    ]
  })
}

async function loadReport() {
  loading.value = true
  try {
    await Promise.all([
      dictStore.getDict('ALARM_TYPE'),
      dictStore.getDict('CASE_TYPE'),
      dictStore.getDict('PLACE_TYPE'),
      dictStore.getDict('RISK_LEVEL'),
      dictStore.getDict('WARN_LEVEL')
    ])
    overview.value = await getReportOverview(queryParams())
    // 图表容器在 v-if 渲染后才存在，等一个 tick 再画
    setTimeout(renderCharts, 0)
  } catch (error) {
    overview.value = null
  } finally {
    loading.value = false
  }
}

function handleReset() {
  filters.range = [dayjs().subtract(29, 'day').format('YYYY-MM-DD'), dayjs().format('YYYY-MM-DD')]
  filters.granularity = 'DAY'
  loadReport()
}

function handleExport() {
  const data = overview.value
  if (!data) return
  const alarmTypes = dictStore.getCached('ALARM_TYPE')
  const caseTypes = dictStore.getCached('CASE_TYPE')
  const placeTypes = dictStore.getCached('PLACE_TYPE')
  const riskLevels = dictStore.getCached('RISK_LEVEL')
  const warnLevels = dictStore.getCached('WARN_LEVEL')
  const eff = data.warningEfficiency || {}

  const wb = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(
    wb,
    XLSX.utils.json_to_sheet([
      { 指标: '统计开始时间', 值: formatDateTime(data.beginTime) },
      { 指标: '统计结束时间', 值: formatDateTime(data.endTime) },
      { 指标: '趋势粒度', 值: data.granularity },
      { 指标: '警情总数', 值: data.alarmTotal },
      { 指标: '待处理警情', 值: data.pendingAlarms },
      { 指标: '已结案警情', 值: data.closedAlarms },
      { 指标: '警情结案率(%)', 值: data.alarmClosedRate },
      { 指标: '案件总数', 值: data.caseTotal },
      { 指标: '已结案案件', 值: data.caseClosed },
      { 指标: '案件结案率(%)', 值: data.caseClosureRate },
      { 指标: '预警总数', 值: data.warningTotal },
      { 指标: '已解决预警', 值: data.warningResolved },
      { 指标: '预警解决率(%)', 值: data.warningResolveRate },
      { 指标: '预警平均响应时长(分钟)', 值: eff.avgResponseMinutes },
      { 指标: '预警平均解决时长(分钟)', 值: eff.avgResolveMinutes }
    ]),
    '概览'
  )
  XLSX.utils.book_append_sheet(
    wb,
    XLSX.utils.json_to_sheet((data.alarmTrend || []).map((item) => ({ 时间: item.date, 警情数: item.count }))),
    '警情趋势'
  )
  XLSX.utils.book_append_sheet(
    wb,
    XLSX.utils.json_to_sheet(
      (data.alarmTypeDist || []).map((item) => ({
        警情类型: getDictLabel(alarmTypes, item.name),
        数量: item.value
      }))
    ),
    '警情类型分布'
  )
  XLSX.utils.book_append_sheet(
    wb,
    XLSX.utils.json_to_sheet(
      (data.alarmTypeDeptCross || []).map((item) => ({
        警情类型: getDictLabel(alarmTypes, item.alarmType),
        部门: item.deptName,
        数量: item.count
      }))
    ),
    '类型部门交叉'
  )
  XLSX.utils.book_append_sheet(
    wb,
    XLSX.utils.json_to_sheet(
      (data.caseTypeStats || []).map((item) => ({
        案件类型: getDictLabel(caseTypes, item.caseType),
        总数: item.total,
        已结案: item.closed,
        '结案率(%)': item.closureRate
      }))
    ),
    '案件类型'
  )
  XLSX.utils.book_append_sheet(
    wb,
    XLSX.utils.json_to_sheet(
      (data.placeAlarmRank || []).map((item) => ({
        场所: item.placeName,
        类别: getDictLabel(placeTypes, item.placeType),
        风险等级: getDictLabel(riskLevels, item.riskLevel),
        警情数: item.alarmCount
      }))
    ),
    '场所排行'
  )
  XLSX.utils.book_append_sheet(
    wb,
    XLSX.utils.json_to_sheet(
      (data.alarmPeakHours || []).map((item) => ({ 时段: item.name, 警情数: item.value }))
    ),
    '高频时段'
  )
  XLSX.utils.book_append_sheet(
    wb,
    XLSX.utils.json_to_sheet(
      (eff.byLevel || []).map((item) => ({
        级别: getDictLabel(warnLevels, item.level),
        预警数: item.total,
        已解决: item.resolved,
        '平均响应(分钟)': item.avgResponseMinutes,
        '平均解决(分钟)': item.avgResolveMinutes
      }))
    ),
    '预警效率'
  )

  XLSX.writeFile(wb, '综合报表_' + dayjs().format('YYYYMMDD_HHmmss') + '.xlsx')
  ElMessage.success('报表已导出')
}

onMounted(loadReport)
</script>

<style scoped>
.filter-card {
  padding: 14px 16px 6px;
  margin-bottom: 12px;
  background: #fff;
  border-radius: var(--sp-card-radius);
  box-shadow: 0 1px 4px rgba(15, 31, 53, 0.06);
}

.filter-tip {
  margin-bottom: 8px;
  font-size: 12px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.kpi-card {
  padding: 16px;
  background: #fff;
  border-radius: var(--sp-card-radius);
  box-shadow: 0 1px 4px rgba(15, 31, 53, 0.06);
}

.kpi-title {
  font-size: 13px;
  color: #5c6b7f;
}

.kpi-main {
  margin: 6px 0 4px;
  font-size: 24px;
  font-weight: 700;
  color: #16243a;
}

.kpi-unit {
  font-size: 12px;
  font-weight: 400;
  color: #8a97a8;
}

.kpi-sub {
  font-size: 12px;
  color: #8a97a8;
}

.kpi-rate {
  padding-top: 8px;
  margin-top: 8px;
  font-size: 12px;
  color: #5c6b7f;
  border-top: 1px dashed #edf0f5;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.chart-card {
  padding: 14px 16px;
  margin-bottom: 12px;
  background: #fff;
  border-radius: var(--sp-card-radius);
  box-shadow: 0 1px 4px rgba(15, 31, 53, 0.06);
}

.chart-grid .chart-card {
  margin-bottom: 0;
}

.chart-wide {
  grid-column: 1 / -1;
}

.chart-head {
  margin-bottom: 8px;
}

.chart-body {
  width: 100%;
  height: 300px;
}

@media (max-width: 1200px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .chart-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
