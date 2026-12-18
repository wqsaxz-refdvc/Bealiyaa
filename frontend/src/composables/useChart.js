// ECharts 实例封装：页面只关心「给什么 option」，实例创建、窗口/容器尺寸变化重绘、卸载释放都在这里。
// 之所以不用 v-chart 之类的库：项目只需要基础图表，自己封装能保证「切页签回来后图表不空白」
// （容器从 0 宽度恢复时 ResizeObserver 会触发 resize），也避免为一个图表引入额外依赖。
import { onBeforeUnmount, onMounted, shallowRef } from 'vue'
import * as echarts from 'echarts'

export function useChart(containerRef) {
  const instance = shallowRef(null)
  let observer = null

  function ensure() {
    if (!instance.value && containerRef.value) {
      instance.value = echarts.init(containerRef.value)
    }
    return instance.value
  }

  function setOption(option) {
    const chart = ensure()
    if (!chart || !option) return
    // notMerge=true：切换时间范围后旧系列不会残留，避免图例越点越多
    chart.setOption(option, true)
  }

  function resize() {
    if (instance.value) instance.value.resize()
  }

  onMounted(() => {
    ensure()
    window.addEventListener('resize', resize)
    if (typeof ResizeObserver !== 'undefined' && containerRef.value) {
      observer = new ResizeObserver(() => resize())
      observer.observe(containerRef.value)
    }
  })

  onBeforeUnmount(() => {
    window.removeEventListener('resize', resize)
    if (observer) {
      observer.disconnect()
      observer = null
    }
    if (instance.value) {
      instance.value.dispose()
      instance.value = null
    }
  })

  return { instance, setOption, resize }
}
