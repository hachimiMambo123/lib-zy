<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import { CaretBottom, CaretTop, Document, Histogram, Stamp, Upload } from '@element-plus/icons-vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

import { getDashboard } from '@/api/dashboard'
import type { DashboardData, DashboardMetric } from '@/types/dashboard'

/**
 * 首页工作台（需求 M02-001 ~ M02-004）。
 *
 * 结构与文案对照线上 /home：
 *   - 顶部四张指标卡片：数值 + 名称 + 辅助说明 + 环比（涨绿降红、带箭头）；
 *     线上四张卡片的图标底色依次是蓝、绿、紫、橙，这里用同一套配色；
 *   - 各类型文件数量（柱状图，柱顶显示数值），副标题「全库文件按类型分布统计」；
 *   - 近 7 日趋势分析（两条平滑折线：上传数、访问量），副标题「上传数 & 访问量变化」，
 *     横轴是 M/D 的日期（含今天在内的 7 天）；
 *   - 操作类型分布（环形图，环上标「N次 (P%)」、右侧图例），副标题「今日各类型占比」。
 *
 * 图表用 ECharts（与线上同一套库），按需引入柱/折线/饼三种图 + 网格、提示、图例、Canvas 渲染器，
 * 不整包引入。数据按文档可见性由服务端裁剪。
 *
 * 刷新：线上首页没有刷新按钮，需求 M02 的业务规则要求"图表数据应可刷新"——
 * 本项目同样不加按钮（R1），刷新即重新进入首页（浏览器刷新或点顶部主页标签），重新取一次数。
 */
defineOptions({ name: 'Dashboard' })

echarts.use([BarChart, LineChart, PieChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

/** 卡片图标底色：蓝、绿、紫、橙，与线上四张卡片的顺序一致 */
const CARD_PALETTE = ['#3b82f6', '#10b981', '#8b5cf6', '#f59e0b']

/** 图表配色：一组柔和的分类色，柱状图与环形图共用 */
const CHART_PALETTE = [
  '#b58b6a',
  '#7c93b5',
  '#8fbf9f',
  '#e0b352',
  '#a98bd4',
  '#c98b96',
  '#79b5c0',
  '#c0b79a',
]

const loading = ref(false)
const data = ref<DashboardData | null>(null)

const fileTypeRef = ref<HTMLElement | null>(null)
const trendRef = ref<HTMLElement | null>(null)
const operationRef = ref<HTMLElement | null>(null)
const charts = shallowRef<Array<ReturnType<typeof echarts.init>>>([])

onMounted(async () => {
  await loadData()
  window.addEventListener('resize', resizeCharts)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  charts.value.forEach((chart) => chart.dispose())
  charts.value = []
})

async function loadData(): Promise<void> {
  loading.value = true
  try {
    data.value = await getDashboard()
    // 等 DOM 更新后再初始化图表（容器要先有宽高）
    await Promise.resolve()
    renderCharts()
  } catch {
    // 提示由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

function renderCharts(): void {
  if (!data.value) {
    return
  }
  charts.value.forEach((chart) => chart.dispose())
  charts.value = []

  const fileTypes = data.value.fileTypeCounts
  if (fileTypeRef.value) {
    const chart = echarts.init(fileTypeRef.value)
    chart.setOption({
      grid: { left: 40, right: 16, top: 24, bottom: 32 },
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      xAxis: {
        type: 'category',
        data: fileTypes.map((item) => item.label),
        axisTick: { show: false },
        axisLine: { lineStyle: { color: '#dcdfe6' } },
        axisLabel: { color: '#606266' },
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        axisLabel: { color: '#909399' },
        splitLine: { lineStyle: { type: 'dashed', color: '#ebeef5' } },
      },
      series: [
        {
          type: 'bar',
          barMaxWidth: 42,
          data: fileTypes.map((item, index) => ({
            value: item.count,
            itemStyle: { color: CHART_PALETTE[index % CHART_PALETTE.length] },
          })),
          // 柱顶显示数值（线上每根柱子上都有数字）
          label: { show: true, position: 'top', color: '#606266' },
        },
      ],
    })
    charts.value.push(chart)
  }

  const trend = data.value.trend
  if (trendRef.value) {
    const chart = echarts.init(trendRef.value)
    chart.setOption({
      color: ['#7c93b5', '#8fbf9f'],
      grid: { left: 40, right: 20, top: 44, bottom: 32 },
      tooltip: { trigger: 'axis' },
      legend: { data: ['上传数', '访问量'], top: 6, icon: 'roundRect', textStyle: { color: '#606266' } },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: trend.map((point) => point.date),
        axisTick: { show: false },
        axisLine: { lineStyle: { color: '#dcdfe6' } },
        axisLabel: { color: '#909399' },
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        axisLabel: { color: '#909399' },
        splitLine: { lineStyle: { type: 'dashed', color: '#ebeef5' } },
      },
      series: [
        {
          name: '上传数',
          type: 'line',
          smooth: true,
          symbolSize: 6,
          areaStyle: { opacity: 0.12 },
          data: trend.map((point) => point.uploadCount),
        },
        {
          name: '访问量',
          type: 'line',
          smooth: true,
          symbolSize: 6,
          areaStyle: { opacity: 0.12 },
          data: trend.map((point) => point.accessCount),
        },
      ],
    })
    charts.value.push(chart)
  }

  const operations = data.value.operationTypes
  const operationTotal = operations.reduce((sum, item) => sum + item.count, 0)
  if (operationRef.value) {
    const chart = echarts.init(operationRef.value)
    chart.setOption({
      color: CHART_PALETTE,
      tooltip: { trigger: 'item' },
      legend: {
        orient: 'vertical',
        right: 8,
        top: 'middle',
        icon: 'roundRect',
        textStyle: { color: '#606266' },
        data: operations.map((item) => item.label),
      },
      series: [
        {
          type: 'pie',
          radius: ['48%', '72%'],
          center: ['38%', '52%'],
          avoidLabelOverlap: true,
          // 环上标「N次 (P%)」，与线上一致；一条数据都没有时不画环，只留图例
          label: {
            show: operationTotal > 0,
            formatter: '{b}\n{c}次 ({d}%)',
            color: '#606266',
            lineHeight: 16,
          },
          labelLine: { show: operationTotal > 0, length: 10, length2: 12 },
          data: operations.map((item) => ({ name: item.label, value: item.count })),
        },
      ],
    })
    charts.value.push(chart)
  }
}

function resizeCharts(): void {
  charts.value.forEach((chart) => chart.resize())
}

/** 环比文案：涨 +N%、跌 -N%、持平 0%（与线上一样带箭头） */
function changeText(metric: DashboardMetric): string {
  if (metric.changePercent > 0) {
    return `+${metric.changePercent}%`
  }
  return `${metric.changePercent}%`
}

function changeClass(metric: DashboardMetric): string {
  if (metric.changePercent > 0) {
    return 'metric__change--up'
  }
  if (metric.changePercent < 0) {
    return 'metric__change--down'
  }
  return 'metric__change--flat'
}
</script>

<template>
  <div v-loading="loading" class="dashboard">
    <div class="stat-row">
      <el-card shadow="never" class="metric">
        <div class="metric__icon" :style="{ backgroundColor: CARD_PALETTE[0] }">
          <el-icon><Histogram /></el-icon>
        </div>
        <div class="metric__body">
          <div class="metric__value">{{ data?.operationFlow.value ?? 0 }}</div>
          <div class="metric__label">今日操作流水</div>
          <div class="metric__subtitle">{{ data?.operationFlow.subtitle ?? '-' }}</div>
          <div v-if="data" class="metric__change" :class="changeClass(data.operationFlow)">
            {{ changeText(data.operationFlow) }}
            <el-icon v-if="data.operationFlow.changePercent > 0"><CaretTop /></el-icon>
            <el-icon v-else-if="data.operationFlow.changePercent < 0"><CaretBottom /></el-icon>
          </div>
        </div>
      </el-card>

      <el-card shadow="never" class="metric">
        <div class="metric__icon" :style="{ backgroundColor: CARD_PALETTE[1] }">
          <el-icon><Document /></el-icon>
        </div>
        <div class="metric__body">
          <div class="metric__value">{{ data?.documentTotal.value ?? 0 }}</div>
          <div class="metric__label">文档总数</div>
          <div class="metric__subtitle">{{ data?.documentTotal.subtitle ?? '-' }}</div>
          <div v-if="data" class="metric__change" :class="changeClass(data.documentTotal)">
            {{ changeText(data.documentTotal) }}
            <el-icon v-if="data.documentTotal.changePercent > 0"><CaretTop /></el-icon>
            <el-icon v-else-if="data.documentTotal.changePercent < 0"><CaretBottom /></el-icon>
          </div>
        </div>
      </el-card>

      <el-card shadow="never" class="metric">
        <div class="metric__icon" :style="{ backgroundColor: CARD_PALETTE[2] }">
          <el-icon><Upload /></el-icon>
        </div>
        <div class="metric__body">
          <div class="metric__value">{{ data?.dailyUpload.value ?? 0 }}</div>
          <div class="metric__label">当日上传文档</div>
          <div class="metric__subtitle">{{ data?.dailyUpload.subtitle ?? '-' }}</div>
          <div v-if="data" class="metric__change" :class="changeClass(data.dailyUpload)">
            {{ changeText(data.dailyUpload) }}
            <el-icon v-if="data.dailyUpload.changePercent > 0"><CaretTop /></el-icon>
            <el-icon v-else-if="data.dailyUpload.changePercent < 0"><CaretBottom /></el-icon>
          </div>
        </div>
      </el-card>

      <el-card shadow="never" class="metric">
        <div class="metric__icon" :style="{ backgroundColor: CARD_PALETTE[3] }">
          <el-icon><Stamp /></el-icon>
        </div>
        <div class="metric__body">
          <div class="metric__value">{{ data?.dailyApproval.value ?? 0 }}</div>
          <div class="metric__label">当日审批数量</div>
          <div class="metric__subtitle">{{ data?.dailyApproval.subtitle ?? '-' }}</div>
          <div v-if="data" class="metric__change" :class="changeClass(data.dailyApproval)">
            {{ changeText(data.dailyApproval) }}
            <el-icon v-if="data.dailyApproval.changePercent > 0"><CaretTop /></el-icon>
            <el-icon v-else-if="data.dailyApproval.changePercent < 0"><CaretBottom /></el-icon>
          </div>
        </div>
      </el-card>
    </div>

    <el-card shadow="never" class="panel">
      <div class="panel__header">
        <span class="panel__title">各类型文件数量</span>
        <span class="panel__subtitle">全库文件按类型分布统计</span>
      </div>
      <div ref="fileTypeRef" class="panel__chart panel__chart--tall"></div>
    </el-card>

    <div class="charts-grid">
      <el-card shadow="never" class="panel">
        <div class="panel__header">
          <span class="panel__title">近7日趋势分析</span>
          <span class="panel__subtitle">上传数 &amp; 访问量变化</span>
        </div>
        <div ref="trendRef" class="panel__chart"></div>
      </el-card>

      <el-card shadow="never" class="panel">
        <div class="panel__header">
          <span class="panel__title">操作类型分布</span>
          <span class="panel__subtitle">今日各类型占比</span>
        </div>
        <div ref="operationRef" class="panel__chart"></div>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.stat-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.metric :deep(.el-card__body) {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 20px;
}

.metric__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: 10px;
  color: #fff;
  font-size: 24px;
}

.metric__value {
  font-size: 26px;
  font-weight: 600;
  line-height: 1.2;
  color: var(--el-text-color-primary);
}

.metric__label {
  font-size: 14px;
  color: var(--el-text-color-primary);
}

.metric__subtitle {
  margin-top: 2px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.metric__change {
  display: flex;
  align-items: center;
  gap: 2px;
  margin-top: 2px;
  font-size: 12px;
  font-weight: 600;
}

.metric__change--up,
.metric__change--flat {
  color: #10b981;
}

.metric__change--down {
  color: #f56c6c;
}

.panel__header {
  margin-bottom: 8px;
}

.panel__title {
  font-size: 15px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.panel__subtitle {
  margin-left: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.panel__chart {
  width: 100%;
  height: 280px;
}

.panel__chart--tall {
  height: 300px;
}

.charts-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 12px;
}
</style>
