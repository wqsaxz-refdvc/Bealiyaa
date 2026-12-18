<template>
  <div class="page-container">
    <div class="filter-card">
      <el-form :model="filters" inline @submit.prevent="loadAll">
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
        <el-form-item label="趋势月数">
          <el-select v-model="filters.months" style="width: 130px" @change="loadTrend">
            <el-option :value="6" label="近 6 个月" />
            <el-option :value="12" label="近 12 个月" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" native-type="submit" :loading="loading">查询</el-button>
          <el-button :disabled="loading" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
      <div class="filter-tip text-muted">
        统计接口按当前登录人的数据范围计算，并带 Redis 缓存（按数据范围签名隔离）；区间只作用于警情类型分布与各部门警情数。
      </div>
    </div>

    <div class="chart-grid">
      <div class="chart-card chart-wide">
        <div class="chart-head"><span class="section-title">月度警情趋势</span></div>
        <div ref="trendRef" class="chart-body"></div>
      </div>

      <div class="chart-card">
        <div class="chart-head"><span class="section-title">警情类型分布</span></div>
        <div ref="alarmTypeRef" class="chart-body"></div>
      </div>
      <div class="chart-card">
        <div class="chart-head"><span class="section-title">案件状态分布</span></div>
        <div ref="caseStatusRef" class="chart-body"></div>
      </div>

      <div class="chart-card">
        <div class="chart-head"><span class="section-title">各部门警情数</span></div>
        <div ref="deptRef" class="chart-body"></div>
      </div>
      <div class="chart-card">
        <div class="chart-head"><span class="section-title">人员类别分布</span></div>
        <div ref="personTypeRef" class="chart-body"></div>
      </div>

      <div class="chart-card chart-wide">
        <div class="chart-head"><span class="section-title">场所风险等级分布</span></div>
        <div ref="placeRiskRef" class="chart-body chart-body-short"></div>
      </div>
    </div>
  </div>
</template>

<script setup>
// 统计看板：6 个统计接口 + ECharts。
// 字典类维度（警情类型、案件状态、人员类别、风险等级）后端返回的是英文编码，
// 这里统一用字典 store 翻译成中文再喂给图表，避免图例出现 PENDING / SECURITY 这类原始编码。
import { onMounted, reactive, ref } from 'vue'
import dayjs from 'dayjs'
import { useChart } from '@/composables/useChart'
import { useDictStore } from '@/stores/dict'
import { getDictLabel } from '@/utils/dict'
import {
  getAlarmTypeDist,
  getCaseStatusDist,
  getMonthlyTrend,
  getPersonTypeDist,
  getPlaceRiskDist,
  getDeptAlarmDist
} from '@/api/biz/analysis'

const dictStore = useDictStore()
const loading = ref(false)

const filters = reactive({
  range: null,
  months: 6
})

const trendRef = ref(null)
const alarmTypeRef = ref(null)
const caseStatusRef = ref(null)
const deptRef = ref(null)
const personTypeRef = ref(null)
const placeRiskRef = ref(null)

const trendChart = useChart(trendRef)
const alarmTypeChart = useChart(alarmTypeRef)
const caseStatusChart = useChart(caseStatusRef)
const deptChart = useChart(deptRef)
const personTypeChart = useChart(personTypeRef)
const placeRiskChart = useChart(placeRiskRef)

function timeParams() {
  const range = Array.isArray(filters.range) ? filters.range : []
  if (!range.length) return {}
  // 后端区间为左闭右开，这里把结束日期补到当天 23:59:59，避免漏掉最后一天的数据
  return {
    beginTime: dayjs(range[0]).startOf('day').format('YYYY-MM-DDTHH:mm:ss'),
    endTime: dayjs(range[1]).endOf('day').format('YYYY-MM-DDTHH:mm:ss')
  }
}

function toPieData(items, dictType) {
  const dictItems = dictStore.getCached(dictType)
  return (items || []).map((item) => ({
    name: getDictLabel(dictItems, item.name),
    value: Number(item.value || 0)
  }))
}

function pieOption(data) {
  return {
    tooltip: { trigger: 'item', formatter: '{b}：{c}（{d}%）' },
    legend: { bottom: 0, type: 'scroll' },
    series: [
      {
        type: 'pie',
        radius: ['42%', '68%'],
        center: ['50%', '45%'],
        avoidLabelOverlap: true,
        itemStyle: { borderRadius: 4, borderColor: '#fff', borderWidth: 2 },
        label: { formatter: '{b}\n{d}%' },
        data
      }
    ]
  }
}

function barOption(categories, values, horizontal) {
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: horizontal ? 110 : 40, right: 20, top: 24, bottom: horizontal ? 24 : 48 },
    xAxis: horizontal ? { type: 'value' } : { type: 'category', data: categories, axisLabel: { interval: 0, rotate: categories.length > 6 ? 30 : 0 } },
    yAxis: horizontal ? { type: 'category', data: categories } : { type: 'value' },
    series: [
      {
        type: 'bar',
        data: values,
        barMaxWidth: 28,
        itemStyle: { borderRadius: horizontal ? [0, 4, 4, 0] : [4, 4, 0, 0] }
      }
    ]
  }
}

function lineOption(categories, values) {
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 44, right: 20, top: 24, bottom: 40 },
    xAxis: { type: 'category', data: categories, boundaryGap: false },
    yAxis: { type: 'value' },
    series: [
      {
        type: 'line',
        smooth: true,
        data: values,
        areaStyle: { opacity: 0.12 },
        lineStyle: { width: 2 }
      }
    ]
  }
}

async function loadTrend() {
  const data = await getMonthlyTrend({ months: filters.months })
  const list = Array.isArray(data) ? data : []
  trendChart.setOption(
    lineOption(
      list.map((item) => item.date),
      list.map((item) => Number(item.count || 0))
    )
  )
}

async function loadAll() {
  loading.value = true
  try {
    // 字典先加载，图表才能把编码翻译成中文
    await Promise.all([
      dictStore.getDict('ALARM_TYPE'),
      dictStore.getDict('CASE_STATUS'),
      dictStore.getDict('PERSON_TYPE'),
      dictStore.getDict('RISK_LEVEL')
    ])
    const params = timeParams()
    // allSettled：单个接口失败不影响其他图表展示
    const results = await Promise.allSettled([
      loadTrend(),
      getAlarmTypeDist(params).then((data) => alarmTypeChart.setOption(pieOption(toPieData(data, 'ALARM_TYPE')))),
      getCaseStatusDist().then((data) => caseStatusChart.setOption(pieOption(toPieData(data, 'CASE_STATUS')))),
      getDeptAlarmDist(params).then((data) => {
        const list = Array.isArray(data) ? data : []
        deptChart.setOption(
          barOption(
            list.map((item) => item.name),
            list.map((item) => Number(item.value || 0)),
            true
          )
        )
      }),
      getPersonTypeDist().then((data) => personTypeChart.setOption(pieOption(toPieData(data, 'PERSON_TYPE')))),
      getPlaceRiskDist().then((data) => placeRiskChart.setOption(pieOption(toPieData(data, 'RISK_LEVEL'))))
    ])
    results.forEach((result) => {
      if (result.status === 'rejected') {
        // 失败提示已由请求拦截器统一弹出，这里不重复处理
      }
    })
  } finally {
    loading.value = false
  }
}

function handleReset() {
  filters.range = null
  filters.months = 6
  loadAll()
}

onMounted(loadAll)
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

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.chart-card {
  padding: 14px 16px;
  background: #fff;
  border-radius: var(--sp-card-radius);
  box-shadow: 0 1px 4px rgba(15, 31, 53, 0.06);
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

.chart-body-short {
  height: 240px;
}

@media (max-width: 1100px) {
  .chart-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
