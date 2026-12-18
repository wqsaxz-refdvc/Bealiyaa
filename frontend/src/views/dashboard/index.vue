<template>
  <div class="dashboard-page">
    <section class="hero-card">
      <div class="hero-main">
        <div class="hero-greeting">{{ greeting }}，{{ userStore.displayName }}</div>
        <div class="hero-sub">
          <span>{{ todayText }}</span>
          <span v-if="userStore.deptName" class="hero-dot">·</span>
          <span v-if="userStore.deptName">{{ userStore.deptName }}</span>
        </div>
        <p class="hero-tip">
          综合态势驾驶舱：数据按当前登录人的数据范围统计，统计结果带 Redis 缓存（按数据范围签名隔离），
          页面上的数字可能比库里慢几分钟，需要最新值可点右侧「刷新缓存」。
        </p>
      </div>
      <div class="hero-actions">
        <el-button :loading="refreshing" @click="handleRefresh">刷新缓存</el-button>
        <el-button :loading="loading" @click="loadOverview">重新加载</el-button>
      </div>
    </section>

    <el-alert
      v-if="loadError"
      type="warning"
      show-icon
      :closable="false"
      title="无法加载驾驶舱数据：当前账号可能没有「驾驶舱查看」权限，或后端服务未启动。"
    />

    <template v-else>
      <section class="stat-grid">
        <div v-for="item in statCards" :key="item.label" class="stat-card">
          <div class="stat-icon" :style="{ background: item.bg, color: item.color }">
            <el-icon :size="22"><component :is="item.icon" /></el-icon>
          </div>
          <div class="stat-body">
            <div class="stat-label">{{ item.label }}</div>
            <div class="stat-value">
              <span class="stat-number">{{ item.value }}</span>
              <span class="stat-unit">{{ item.unit }}</span>
            </div>
          </div>
          <div class="stat-hint">{{ item.hint }}</div>
        </div>
      </section>

      <section class="chart-grid">
        <div class="panel-card chart-wide">
          <div class="panel-head">
            <span class="panel-title">警情趋势</span>
            <el-radio-group v-model="trendMode" size="small" @change="renderTrend">
              <el-radio-button value="7d">近 7 日</el-radio-button>
              <el-radio-button value="30d">近 30 日</el-radio-button>
            </el-radio-group>
          </div>
          <div ref="trendRef" class="chart-body"></div>
        </div>

        <div class="panel-card">
          <div class="panel-head"><span class="panel-title">警情类型分布</span></div>
          <div ref="typeRef" class="chart-body"></div>
        </div>
        <div class="panel-card">
          <div class="panel-head"><span class="panel-title">案件状态分布</span></div>
          <div ref="caseRef" class="chart-body"></div>
        </div>

        <div class="panel-card">
          <div class="panel-head"><span class="panel-title">各部门警情数 Top 10</span></div>
          <div ref="deptRef" class="chart-body"></div>
        </div>
        <div class="panel-card">
          <div class="panel-head"><span class="panel-title">场所风险等级分布</span></div>
          <div ref="riskRef" class="chart-body"></div>
        </div>

        <div class="panel-card chart-wide">
          <div class="panel-head"><span class="panel-title">警情来源分布</span></div>
          <div ref="sourceRef" class="chart-body chart-body-short"></div>
        </div>
      </section>

      <section class="table-grid">
        <div class="panel-card">
          <div class="panel-head"><span class="panel-title">最新警情</span></div>
          <el-table :data="recentAlarms" size="small" border empty-text="暂无警情">
            <el-table-column label="编号" prop="code" width="150" show-overflow-tooltip>
              <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
            </el-table-column>
            <el-table-column label="标题" prop="title" min-width="160" show-overflow-tooltip />
            <el-table-column label="类型" width="90" align="center">
              <template #default="{ row }"><DictTag type="ALARM_TYPE" :value="row.alarmType" /></template>
            </el-table-column>
            <el-table-column label="紧急程度" width="96" align="center">
              <template #default="{ row }"><DictTag type="ALARM_LEVEL" :value="row.level" /></template>
            </el-table-column>
            <el-table-column label="状态" width="90" align="center">
              <template #default="{ row }"><DictTag type="ALARM_STATUS" :value="row.status" /></template>
            </el-table-column>
            <el-table-column label="部门" prop="deptName" min-width="110" show-overflow-tooltip />
            <el-table-column label="报警时间" width="160">
              <template #default="{ row }">{{ formatDateTime(row.alarmTime) }}</template>
            </el-table-column>
          </el-table>
        </div>

        <div class="panel-card">
          <div class="panel-head"><span class="panel-title">最新预警</span></div>
          <el-table :data="recentWarnings" size="small" border empty-text="暂无预警">
            <el-table-column label="编号" prop="code" width="150" show-overflow-tooltip>
              <template #default="{ row }"><span class="code-text">{{ row.code }}</span></template>
            </el-table-column>
            <el-table-column label="标题" prop="title" min-width="160" show-overflow-tooltip />
            <el-table-column label="级别" width="90" align="center">
              <template #default="{ row }"><DictTag type="WARN_LEVEL" :value="row.level" /></template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }"><DictTag type="WARN_STATUS" :value="row.status" /></template>
            </el-table-column>
            <el-table-column label="责任部门" prop="deptName" min-width="110" show-overflow-tooltip />
            <el-table-column label="生成时间" width="160">
              <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </section>
    </template>
  </div>
</template>

<script setup>
// 综合态势驾驶舱：一个 /dashboard/overview 接口拿到 KPI、趋势、分布与最新列表，再用 ECharts 渲染。
// 接口带缓存与分布式锁防击穿，所以这里不做轮询；需要最新数据时用「刷新缓存」按钮显式失效。
import { computed, onMounted, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import { Bell, Clock, FolderOpened, Warning, UserFilled, Location } from '@element-plus/icons-vue'
import DictTag from '@/components/DictTag.vue'
import { useChart } from '@/composables/useChart'
import { useDictStore } from '@/stores/dict'
import { useUserStore } from '@/stores/user'
import { getDictLabel } from '@/utils/dict'
import { getDashboardOverview, refreshDashboard } from '@/api/biz/analysis'
import { formatDateTime, formatNumber } from '@/utils/format'

const userStore = useUserStore()
const dictStore = useDictStore()

const loading = ref(false)
const refreshing = ref(false)
const loadError = ref(false)
const overview = ref(null)
const trendMode = ref('7d')

const trendRef = ref(null)
const typeRef = ref(null)
const caseRef = ref(null)
const deptRef = ref(null)
const riskRef = ref(null)
const sourceRef = ref(null)

const trendChart = useChart(trendRef)
const typeChart = useChart(typeRef)
const caseChart = useChart(caseRef)
const deptChart = useChart(deptRef)
const riskChart = useChart(riskRef)
const sourceChart = useChart(sourceRef)

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '凌晨好'
  if (hour < 9) return '早上好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const todayText = dayjs().format('YYYY年MM月DD日 dddd')

const recentAlarms = computed(() => (overview.value && overview.value.recentAlarms) || [])
const recentWarnings = computed(() => (overview.value && overview.value.recentWarnings) || [])

function num(value) {
  return formatNumber(value === null || value === undefined ? 0 : value)
}

const statCards = computed(() => {
  const data = overview.value || {}
  const growth = data.alarmGrowthRate
  const growthText = growth === null || growth === undefined ? '' : '环比 ' + Number(growth).toFixed(2) + '%'
  return [
    {
      label: '今日警情',
      value: num(data.todayAlarms),
      unit: '起',
      icon: Bell,
      color: '#1f5fdb',
      bg: '#e8effd',
      hint: '昨日 ' + num(data.yesterdayAlarms) + ' 起' + (growthText ? ' · ' + growthText : '')
    },
    {
      label: '待处理警情',
      value: num(data.pendingAlarms),
      unit: '起',
      icon: Clock,
      color: '#d97706',
      bg: '#fef3e2',
      hint: '警情总数 ' + num(data.totalAlarms) + ' 起'
    },
    {
      label: '在办案件',
      value: num(data.ongoingCases),
      unit: '件',
      icon: FolderOpened,
      color: '#7c3aed',
      bg: '#f1eafe',
      hint: '案件总数 ' + num(data.totalCases) + ' 件'
    },
    {
      label: '待处置预警',
      value: num(data.pendingWarnings),
      unit: '条',
      icon: Warning,
      color: '#dc2626',
      bg: '#fdeaea',
      hint: '未结案状态合计'
    },
    {
      label: '重点人员',
      value: num(data.keyPersons),
      unit: '人',
      icon: UserFilled,
      color: '#0f9d8a',
      bg: '#e2f6f2',
      hint: '人员总数 ' + num(data.totalPersons) + ' 人'
    },
    {
      label: '高风险场所',
      value: num(data.highRiskPlaces),
      unit: '处',
      icon: Location,
      color: '#db2777',
      bg: '#fce8f1',
      hint: '场所总数 ' + num(data.totalPlaces) + ' 处 · 涉案物品 ' + num(data.totalItems) + ' 件'
    }
  ]
})

function pieOption(data) {
  return {
    tooltip: { trigger: 'item', formatter: '{b}：{c}（{d}%）' },
    legend: { bottom: 0, type: 'scroll' },
    series: [
      {
        type: 'pie',
        radius: ['42%', '68%'],
        center: ['50%', '45%'],
        itemStyle: { borderRadius: 4, borderColor: '#fff', borderWidth: 2 },
        label: { formatter: '{b}\n{d}%' },
        data
      }
    ]
  }
}

function toPie(items, dictType) {
  const dictItems = dictStore.getCached(dictType)
  return (items || []).map((item) => ({
    name: getDictLabel(dictItems, item.name),
    value: Number(item.value || 0)
  }))
}

function renderTrend() {
  const data = overview.value
  if (!data) return
  const list = trendMode.value === '30d' ? data.trend30d || [] : data.trend7d || []
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 44, right: 20, top: 24, bottom: 40 },
    xAxis: { type: 'category', data: list.map((item) => item.date), boundaryGap: false },
    yAxis: { type: 'value' },
    series: [
      {
        type: 'line',
        smooth: true,
        areaStyle: { opacity: 0.12 },
        lineStyle: { width: 2 },
        data: list.map((item) => Number(item.count || 0))
      }
    ]
  })
}

function renderCharts() {
  const data = overview.value
  if (!data) return
  renderTrend()
  typeChart.setOption(pieOption(toPie(data.alarmTypeDist, 'ALARM_TYPE')))
  caseChart.setOption(pieOption(toPie(data.caseStatusDist, 'CASE_STATUS')))
  riskChart.setOption(pieOption(toPie(data.riskLevelDist, 'RISK_LEVEL')))
  sourceChart.setOption(pieOption(toPie(data.alarmSourceDist, 'ALARM_SOURCE')))

  const rank = data.deptAlarmRank || []
  deptChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 110, right: 20, top: 24, bottom: 28 },
    xAxis: { type: 'value' },
    yAxis: { type: 'category', data: rank.map((item) => item.name) },
    series: [
      {
        type: 'bar',
        barMaxWidth: 22,
        itemStyle: { borderRadius: [0, 4, 4, 0] },
        data: rank.map((item) => Number(item.value || 0))
      }
    ]
  })
}

async function loadOverview() {
  loading.value = true
  try {
    await Promise.all([
      dictStore.getDict('ALARM_TYPE'),
      dictStore.getDict('CASE_STATUS'),
      dictStore.getDict('RISK_LEVEL'),
      dictStore.getDict('ALARM_SOURCE')
    ])
    overview.value = await getDashboardOverview()
    loadError.value = false
    // 图表容器在 v-if 渲染后才存在，等一个 tick 再画
    setTimeout(renderCharts, 0)
  } catch (error) {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

async function handleRefresh() {
  refreshing.value = true
  try {
    const cleared = await refreshDashboard()
    ElMessage.success('已清理 ' + num(cleared) + ' 个统计缓存键')
    await loadOverview()
  } catch (error) {
    // 5 秒内只允许刷新一次，超限提示由拦截器给出
  } finally {
    refreshing.value = false
  }
}

onMounted(loadOverview)
</script>

<style scoped>
.dashboard-page {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.hero-card {
  position: relative;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  padding: 22px 26px;
  overflow: hidden;
  color: #fff;
  background: linear-gradient(110deg, #1848ad 0%, #1f5fdb 48%, #2f7df6 100%);
  border-radius: 12px;
  box-shadow: 0 8px 22px rgba(31, 95, 219, 0.22);
}

.hero-greeting {
  margin-bottom: 8px;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.hero-sub {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
  font-size: 13px;
  color: rgba(235, 243, 255, 0.9);
}

.hero-dot {
  opacity: 0.6;
}

.hero-tip {
  max-width: 760px;
  margin: 0;
  font-size: 12.5px;
  line-height: 1.7;
  color: rgba(225, 237, 255, 0.85);
}

.hero-actions {
  position: relative;
  z-index: 1;
  display: flex;
  flex-shrink: 0;
  gap: 8px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.stat-card {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  padding: 16px;
  background: #fff;
  border-radius: var(--sp-card-radius);
  box-shadow: 0 1px 4px rgba(15, 31, 53, 0.06);
}

.stat-icon {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 46px;
  height: 46px;
  border-radius: 12px;
}

.stat-body {
  min-width: 0;
}

.stat-label {
  margin-bottom: 4px;
  font-size: 13px;
  color: #5c6b7f;
}

.stat-value {
  display: flex;
  align-items: baseline;
  gap: 4px;
}

.stat-number {
  font-size: 24px;
  font-weight: 700;
  line-height: 1;
  color: #16243a;
}

.stat-unit {
  font-size: 12px;
  color: #8a97a8;
}

.stat-hint {
  flex-basis: 100%;
  padding-top: 10px;
  margin-top: 2px;
  font-size: 12px;
  color: #9aa6b5;
  border-top: 1px dashed #edf0f5;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.chart-wide {
  grid-column: 1 / -1;
}

.table-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
  gap: 12px;
}

.panel-card {
  min-width: 0;
  padding: 16px 18px;
  background: #fff;
  border-radius: var(--sp-card-radius);
  box-shadow: 0 1px 4px rgba(15, 31, 53, 0.06);
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.panel-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
}

.chart-body {
  width: 100%;
  height: 300px;
}

.chart-body-short {
  height: 240px;
}

@media (min-width: 1600px) {
  .stat-grid {
    grid-template-columns: repeat(6, minmax(0, 1fr));
  }
}

@media (max-width: 1100px) {
  .chart-grid,
  .table-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
