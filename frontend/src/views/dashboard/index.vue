<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { CaretBottom, CaretTop, Document, Right } from '@element-plus/icons-vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GraphicComponent, GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

import { getDashboard } from '@/api/dashboard'
import { docStatusLabel } from '@/constants/document'
import { useUserStore } from '@/stores/user'
import type { DashboardData, OperationTypeCount } from '@/types/dashboard'

/**
 * 首页工作台：展示当前用户可见范围内的指标、图表与工作入口。
 */
defineOptions({ name: 'Dashboard' })

echarts.use([BarChart, LineChart, PieChart, GraphicComponent, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const router = useRouter()
const userStore = useUserStore()

const CHART_INK = '#24466d'
const CHART_MUTED = '#91a3bd'
const CHART_LINE = '#edf2f8'

const FILE_TYPE_COLORS = [
  '#1f6fe5',
  '#218c87',
  '#c78b2c',
  '#567ca8',
  '#8c6f5a',
  '#7185a3',
  '#b0846a',
  '#b6c3d4',
]

const STATUS_COLORS: Record<number, string> = {
  1: '#567ca8',
  2: '#c78b2c',
  3: '#218c87',
  4: '#d94b62',
  5: '#b6c3d4',
}

const OPERATION_COLORS = ['#1f6fe5', '#218c87', '#c78b2c', '#567ca8', '#8c6f5a', '#b6c3d4']

const CHANGE_TYPE_LABELS: Record<string, string> = {
  CREATE_DOC: '创建文档',
  UPDATE_META: '编辑信息',
  UPLOAD_VERSION: '上传版本',
  PUBLISH: '发布文档',
  VOID: '作废文档',
  ROLLBACK: '回滚版本',
  SUBMIT_APPROVAL: '提交审核',
  APPROVE: '审批通过',
  REJECT: '审批驳回',
}

const loading = ref(false)
const data = ref<DashboardData | null>(null)
const lastUpdated = ref('')
const recentTab = ref<'docs' | 'changes'>('docs')

const rootRef = ref<HTMLElement | null>(null)
const trendRef = ref<HTMLElement | null>(null)
const statusRef = ref<HTMLElement | null>(null)
const fileTypeRef = ref<HTMLElement | null>(null)
const charts = shallowRef<Array<ReturnType<typeof echarts.init>>>([])
let resizeObserver: ResizeObserver | null = null

const displayName = computed(() => userStore.displayName || '管理员')
const canViewDocuments = computed(() => userStore.hasPermission('doc:document:view'))
const canViewWorkflow = computed(() => userStore.hasPermission('workflow:task:view'))
const canViewChanges = computed(() => userStore.hasPermission('log:docChange:view'))

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) {
    return '夜深了'
  }
  if (hour < 12) {
    return '上午好'
  }
  if (hour < 18) {
    return '下午好'
  }
  return '晚上好'
})

const dateText = computed(() => {
  const now = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()]
  return `${now.getFullYear()}.${String(now.getMonth() + 1).padStart(2, '0')}.${String(now.getDate()).padStart(2, '0')} 星期${week}`
})

const metricCards = computed(() => {
  const current = data.value
  return [
    {
      key: 'operationFlow',
      index: '01',
      label: '今日操作流水',
      value: current?.operationFlow.value ?? 0,
      subtitle: current?.operationFlow.subtitle ?? '成功 0 / 失败 0',
      change: current?.operationFlow.changePercent ?? 0,
      icon: 'Histogram',
      tone: 'accent',
    },
    {
      key: 'documentTotal',
      index: '02',
      label: '文档总数',
      value: current?.documentTotal.value ?? 0,
      subtitle: current?.documentTotal.subtitle ?? '本年新增 0',
      change: current?.documentTotal.changePercent ?? 0,
      icon: 'Files',
      tone: 'pine',
    },
    {
      key: 'dailyUpload',
      index: '03',
      label: '当日上传文档',
      value: current?.dailyUpload.value ?? 0,
      subtitle: current?.dailyUpload.subtitle ?? '今日新增上传数量',
      change: current?.dailyUpload.changePercent ?? 0,
      icon: 'UploadFilled',
      tone: 'gold',
    },
    {
      key: 'dailyApproval',
      index: '04',
      label: '当日审批数量',
      value: current?.dailyApproval.value ?? 0,
      subtitle: current?.dailyApproval.subtitle ?? '今日审批处理总次数',
      change: current?.dailyApproval.changePercent ?? 0,
      icon: 'Stamp',
      tone: 'slate',
    },
  ]
})

const statusTotal = computed(
  () => data.value?.statusCounts.reduce((sum, item) => sum + item.count, 0) ?? 0,
)

const publishedCount = computed(
  () => data.value?.statusCounts.find((item) => item.status === 3)?.count ?? 0,
)

const operationTotal = computed(
  () => data.value?.operationTypes.reduce((sum, item) => sum + item.count, 0) ?? 0,
)

const uploadTotal = computed(
  () => data.value?.trend.reduce((sum, item) => sum + item.uploadCount, 0) ?? 0,
)

const heroSummary = computed(() => {
  if (!data.value) {
    return '正在读取今天的文档数据…'
  }
  const pending = data.value.pendingTaskTotal
  const lead = pending > 0 ? `今天有 ${pending} 项审批等待处理` : '当前没有待处理的审批'
  return `${lead}，最近 7 天共上传 ${uploadTotal.value} 个文档版本。`
})

onMounted(async () => {
  await loadData()
  if (rootRef.value) {
    resizeObserver = new ResizeObserver(() => resizeCharts())
    resizeObserver.observe(rootRef.value)
  }
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  resizeObserver = null
  charts.value.forEach((chart) => chart.dispose())
  charts.value = []
})

async function loadData(): Promise<void> {
  loading.value = true
  try {
    data.value = await getDashboard()
    lastUpdated.value = new Date().toLocaleTimeString('zh-CN', {
      hour: '2-digit',
      minute: '2-digit',
    })
    await nextTick()
    renderCharts()
  } catch {
    // 提示由请求拦截器统一处理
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

  renderTrend()
  renderStatus()
  renderFileTypes()
}

function renderTrend(): void {
  if (!trendRef.value || !data.value) {
    return
  }
  const chart = echarts.init(trendRef.value)
  const points = data.value.trend
  chart.setOption({
    color: ['#1f6fe5', '#218c87'],
    grid: { left: 8, right: 18, top: 38, bottom: 4, containLabel: true },
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#18304f',
      borderWidth: 0,
      padding: [10, 14],
      textStyle: { color: '#ffffff', fontSize: 12 },
      axisPointer: { type: 'line', lineStyle: { color: '#b9c9df', type: 'dashed' } },
    },
    legend: {
      right: 4,
      top: 2,
      icon: 'circle',
      itemWidth: 7,
      itemHeight: 7,
      itemGap: 18,
      textStyle: { color: CHART_MUTED, fontSize: 11 },
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: points.map((point) => point.date),
      axisTick: { show: false },
      axisLine: { lineStyle: { color: '#d5dfec' } },
      axisLabel: { color: CHART_MUTED, fontSize: 11, margin: 14 },
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { color: CHART_MUTED, fontSize: 11 },
      splitLine: { lineStyle: { color: CHART_LINE, type: 'dashed' } },
    },
    series: [
      {
        name: '上传数',
        type: 'line',
        smooth: 0.35,
        showSymbol: false,
        symbol: 'circle',
        symbolSize: 7,
        lineStyle: { width: 2.4 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(169, 79, 47, 0.22)' },
            { offset: 1, color: 'rgba(169, 79, 47, 0.01)' },
          ]),
        },
        data: points.map((point) => point.uploadCount),
      },
      {
        name: '访问量',
        type: 'line',
        smooth: 0.35,
        showSymbol: false,
        symbol: 'circle',
        symbolSize: 7,
        lineStyle: { width: 2.4 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(56, 100, 84, 0.18)' },
            { offset: 1, color: 'rgba(56, 100, 84, 0.01)' },
          ]),
        },
        data: points.map((point) => point.accessCount),
      },
    ],
  })
  charts.value.push(chart)
}

function renderStatus(): void {
  if (!statusRef.value || !data.value) {
    return
  }
  const chart = echarts.init(statusRef.value)
  const statuses = data.value.statusCounts
  chart.setOption({
    color: statuses.map((item) => STATUS_COLORS[item.status] ?? '#b6c3d4'),
    tooltip: {
      trigger: 'item',
      backgroundColor: '#18304f',
      borderWidth: 0,
      padding: [10, 14],
      textStyle: { color: '#ffffff', fontSize: 12 },
      formatter: '{b}<br/>{c} 份 · {d}%',
    },
    series: [
      {
        type: 'pie',
        radius: ['62%', '84%'],
        center: ['50%', '50%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#ffffff', borderWidth: 3 },
        label: { show: false },
        labelLine: { show: false },
        emphasis: { scale: true, scaleSize: 4 },
        data: statuses.map((item) => ({ name: item.label, value: item.count })),
      },
    ],
    graphic: [
      {
        type: 'text',
        left: 'center',
        top: '39%',
        style: {
          text: String(statusTotal.value),
          fill: CHART_INK,
          font: '600 30px "Iowan Old Style", Georgia, "Songti SC", serif',
          textAlign: 'center',
        },
      },
      {
        type: 'text',
        left: 'center',
        top: '55%',
        style: {
          text: '文档总数',
          fill: CHART_MUTED,
          font: '11px "Microsoft YaHei", sans-serif',
          textAlign: 'center',
        },
      },
    ],
  })
  charts.value.push(chart)
}

function renderFileTypes(): void {
  if (!fileTypeRef.value || !data.value) {
    return
  }
  const chart = echarts.init(fileTypeRef.value)
  const items = data.value.fileTypeCounts
  chart.setOption({
    grid: { left: 4, right: 34, top: 4, bottom: 4, containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: '#18304f',
      borderWidth: 0,
      padding: [10, 14],
      textStyle: { color: '#ffffff', fontSize: 12 },
    },
    xAxis: {
      type: 'value',
      minInterval: 1,
      axisLabel: { show: false },
      splitLine: { show: false },
      axisLine: { show: false },
      axisTick: { show: false },
    },
    yAxis: {
      type: 'category',
      inverse: true,
      data: items.map((item) => item.label),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#456287', fontSize: 12, margin: 12 },
    },
    series: [
      {
        type: 'bar',
        barWidth: 11,
        data: items.map((item, index) => ({
          value: item.count,
          itemStyle: {
            color: FILE_TYPE_COLORS[index % FILE_TYPE_COLORS.length],
            borderRadius: [0, 6, 6, 0],
          },
        })),
        label: {
          show: true,
          position: 'right',
          color: CHART_MUTED,
          fontSize: 11,
          distance: 8,
        },
        showBackground: true,
        backgroundStyle: { color: '#edf3fa', borderRadius: 6 },
      },
    ],
  })
  charts.value.push(chart)
}

function resizeCharts(): void {
  charts.value.forEach((chart) => chart.resize())
}

function changeText(value: number): string {
  return value > 0 ? `+${value}%` : `${value}%`
}

function changeClass(value: number): string {
  if (value > 0) {
    return 'is-up'
  }
  if (value < 0) {
    return 'is-down'
  }
  return 'is-flat'
}

function operationPercent(item: OperationTypeCount): number {
  if (operationTotal.value === 0) {
    return 0
  }
  return Math.round((item.count / operationTotal.value) * 100)
}

function statusTagType(status: number): 'primary' | 'success' | 'info' | 'warning' | 'danger' {
  const map: Record<number, 'primary' | 'success' | 'info' | 'warning' | 'danger'> = {
    1: 'info',
    2: 'warning',
    3: 'success',
    4: 'danger',
    5: 'info',
  }
  return map[status] ?? 'info'
}

function changeLabel(type: string): string {
  return CHANGE_TYPE_LABELS[type] ?? type
}

function changeTone(type: string): string {
  if (['CREATE_DOC', 'PUBLISH', 'APPROVE'].includes(type)) {
    return 'is-positive'
  }
  if (['VOID', 'REJECT'].includes(type)) {
    return 'is-negative'
  }
  if (type === 'SUBMIT_APPROVAL') {
    return 'is-pending'
  }
  return 'is-neutral'
}

function relativeTime(value: string | null | undefined): string {
  if (!value) {
    return '-'
  }
  const target = new Date(value)
  if (Number.isNaN(target.getTime())) {
    return value
  }
  const diff = Date.now() - target.getTime()
  const minute = 60 * 1000
  const hour = 60 * minute
  if (diff < minute) {
    return '刚刚'
  }
  if (diff < hour) {
    return `${Math.floor(diff / minute)} 分钟前`
  }
  if (diff < 24 * hour) {
    return `${Math.floor(diff / hour)} 小时前`
  }
  const month = target.getMonth() + 1
  const day = target.getDate()
  return `${month}/${day} ${String(target.getHours()).padStart(2, '0')}:${String(target.getMinutes()).padStart(2, '0')}`
}

function goDocuments(): void {
  if (canViewDocuments.value) {
    router.push('/doc/documents')
  }
}

function goWorkflow(): void {
  if (canViewWorkflow.value) {
    router.push('/workflow/tasks')
  }
}

function goChanges(): void {
  if (canViewChanges.value) {
    router.push('/log/doc-change-logs')
  }
}

function openDocument(id: number): void {
  if (canViewDocuments.value) {
    router.push({ name: 'DocDocumentDetail', params: { id } })
  }
}
</script>

<template>
  <div ref="rootRef" v-loading="loading" class="dashboard">
    <section class="hero">
      <div class="hero__content">
        <p class="hero__eyebrow">WORKBENCH · {{ dateText }}</p>
        <h1 class="hero__title">{{ greeting }}，{{ displayName }}</h1>
        <p class="hero__desc">{{ heroSummary }}</p>
        <div class="hero__actions">
          <button v-if="canViewDocuments" class="hero__action" type="button" @click="goDocuments">
            进入文档台账
            <el-icon><Right /></el-icon>
          </button>
          <button
            v-if="canViewWorkflow"
            class="hero__action is-ghost"
            type="button"
            @click="goWorkflow"
          >
            处理审批任务
            <el-icon><Right /></el-icon>
          </button>
          <span class="hero__updated">数据截至 {{ lastUpdated || '—' }}</span>
        </div>
      </div>

      <div class="hero__stats">
        <div class="hero__stat">
          <span>待办审批</span>
          <strong>{{ data?.pendingTaskTotal ?? 0 }}</strong>
          <small>项</small>
        </div>
        <div class="hero__stat">
          <span>已发布文档</span>
          <strong>{{ publishedCount }}</strong>
          <small>份</small>
        </div>
        <div class="hero__stat">
          <span>今日上传</span>
          <strong>{{ data?.dailyUpload.value ?? 0 }}</strong>
          <small>份</small>
        </div>
      </div>

      <span class="hero__watermark" aria-hidden="true">ARCHIVE</span>
    </section>

    <section class="metric-grid">
      <article
        v-for="card in metricCards"
        :key="card.key"
        class="metric-card"
        :class="`metric-card--${card.tone}`"
      >
        <div class="metric-card__head">
          <span class="metric-card__index">{{ card.index }}</span>
          <span class="metric-card__icon">
            <el-icon><component :is="card.icon" /></el-icon>
          </span>
        </div>
        <div class="metric-card__label">{{ card.label }}</div>
        <div class="metric-card__value">{{ card.value }}</div>
        <div class="metric-card__foot">
          <span class="metric-card__subtitle">{{ card.subtitle }}</span>
          <span class="metric-card__change" :class="changeClass(card.change)">
            <el-icon v-if="card.change > 0"><CaretTop /></el-icon>
            <el-icon v-else-if="card.change < 0"><CaretBottom /></el-icon>
            {{ changeText(card.change) }}
          </span>
        </div>
      </article>
    </section>

    <section class="overview-grid">
      <article class="panel">
        <header class="panel__head">
          <div>
            <h2 class="panel__title">近 7 日趋势</h2>
            <p class="panel__hint">上传版本与文档访问量</p>
          </div>
          <span class="panel__stamp">7 DAYS</span>
        </header>
        <div ref="trendRef" class="chart chart--trend"></div>
      </article>

      <article class="panel">
        <header class="panel__head">
          <div>
            <h2 class="panel__title">文档状态</h2>
            <p class="panel__hint">按当前可见范围统计</p>
          </div>
          <span class="panel__stamp">{{ statusTotal }} 份</span>
        </header>
        <div class="status-layout">
          <div ref="statusRef" class="chart chart--status"></div>
          <div class="status-legend">
            <div v-for="item in data?.statusCounts ?? []" :key="item.status" class="status-legend__row">
              <span
                class="status-legend__dot"
                :style="{ backgroundColor: STATUS_COLORS[item.status] }"
              ></span>
              <span class="status-legend__label">{{ item.label }}</span>
              <strong class="status-legend__value">{{ item.count }}</strong>
              <span class="status-legend__percent">
                {{ statusTotal ? Math.round((item.count / statusTotal) * 100) : 0 }}%
              </span>
            </div>
          </div>
        </div>
      </article>
    </section>

    <section class="split-grid">
      <article class="panel">
        <header class="panel__head">
          <div>
            <h2 class="panel__title">各类型文件数量</h2>
            <p class="panel__hint">按版本原文件后缀归类</p>
          </div>
          <span class="panel__stamp">FILE TYPES</span>
        </header>
        <div ref="fileTypeRef" class="chart chart--file"></div>
      </article>

      <article class="panel">
        <header class="panel__head">
          <div>
            <h2 class="panel__title">操作类型分布</h2>
            <p class="panel__hint">今日操作日志的分类占比</p>
          </div>
          <span class="panel__stamp">{{ operationTotal }} 次</span>
        </header>
        <div class="operation-list">
          <div
            v-for="(item, index) in data?.operationTypes ?? []"
            :key="item.label"
            class="operation-row"
          >
            <span
              class="operation-row__dot"
              :style="{ backgroundColor: OPERATION_COLORS[index % OPERATION_COLORS.length] }"
            ></span>
            <span class="operation-row__label">{{ item.label }}</span>
            <span class="operation-row__track">
              <span
                class="operation-row__bar"
                :style="{
                  width: `${operationPercent(item)}%`,
                  backgroundColor: OPERATION_COLORS[index % OPERATION_COLORS.length],
                }"
              ></span>
            </span>
            <span class="operation-row__value">{{ item.count }}<small>次</small></span>
            <span class="operation-row__percent">{{ operationPercent(item) }}%</span>
          </div>
          <p v-if="operationTotal === 0" class="list-empty">今日暂无操作记录</p>
        </div>
      </article>
    </section>

    <section class="bottom-grid">
      <article class="panel">
        <header class="panel__head">
          <div>
            <h2 class="panel__title">待办审批</h2>
            <p class="panel__hint">分配给我且尚未处理的任务</p>
          </div>
          <button v-if="canViewWorkflow" class="panel__link" type="button" @click="goWorkflow">
            全部任务
            <el-icon><Right /></el-icon>
          </button>
        </header>
        <div v-if="data?.pendingTasks.length" class="task-list">
          <button
            v-for="task in data.pendingTasks"
            :key="task.id"
            class="task-row"
            type="button"
            @click="goWorkflow"
          >
            <span class="task-row__mark"></span>
            <span class="task-row__main">
              <span class="task-row__title">{{ task.businessTitle || task.docName }}</span>
              <span class="task-row__meta">
                {{ task.businessNo }} · 版本 {{ task.versionNo || '-' }} · {{ task.starterName || '-' }} 发起
              </span>
            </span>
            <span class="task-row__side">
              <span class="task-row__badge">待处理</span>
              <span class="task-row__time">{{ relativeTime(task.assignedAt) }}</span>
            </span>
          </button>
        </div>
        <p v-else class="list-empty">当前没有待处理的审批任务</p>
      </article>

      <article class="panel">
        <header class="panel__head">
          <div>
            <h2 class="panel__title">{{ recentTab === 'docs' ? '最近更新' : '最近动态' }}</h2>
            <p class="panel__hint">
              {{ recentTab === 'docs' ? '按文档更新时间排序' : '文档生命周期中的关键动作' }}
            </p>
          </div>
          <div class="panel__switch">
            <button
              type="button"
              :class="{ 'is-active': recentTab === 'docs' }"
              @click="recentTab = 'docs'"
            >
              最近更新
            </button>
            <button
              type="button"
              :class="{ 'is-active': recentTab === 'changes' }"
              @click="recentTab = 'changes'"
            >
              最近动态
            </button>
          </div>
        </header>

        <div v-if="recentTab === 'docs'" class="doc-list">
          <button
            v-for="doc in data?.recentDocuments ?? []"
            :key="doc.id"
            class="doc-row"
            type="button"
            @click="openDocument(doc.id)"
          >
            <span class="doc-row__icon"><el-icon><Document /></el-icon></span>
            <span class="doc-row__main">
              <span class="doc-row__name">{{ doc.docName }}</span>
              <span class="doc-row__meta">
                {{ doc.docNo }} · {{ doc.categoryName || '未分类' }} · v{{ doc.latestVersionNo || '-' }}
              </span>
            </span>
            <span class="doc-row__side">
              <el-tag :type="statusTagType(doc.status)" size="small">
                {{ docStatusLabel(doc.status) }}
              </el-tag>
              <span class="doc-row__time">{{ relativeTime(doc.updatedAt) }}</span>
            </span>
          </button>
          <p v-if="!data?.recentDocuments.length" class="list-empty">暂无最近更新的文档</p>
        </div>

        <div v-else class="change-list">
          <div
            v-for="change in data?.recentChanges ?? []"
            :key="change.id"
            class="change-row"
          >
            <span class="change-row__dot" :class="changeTone(change.changeType)"></span>
            <div class="change-row__main">
              <div class="change-row__head">
                <span class="change-row__action">{{ changeLabel(change.changeType) }}</span>
                <span class="change-row__time">{{ relativeTime(change.createdAt) }}</span>
              </div>
              <span class="change-row__doc">{{ change.docName }}</span>
              <p class="change-row__summary">{{ change.changeSummary || '—' }}</p>
            </div>
          </div>
          <p v-if="!data?.recentChanges.length" class="list-empty">暂无文档动态</p>
          <button v-if="canViewChanges" class="panel__more" type="button" @click="goChanges">
            查看全部变更记录
            <el-icon><Right /></el-icon>
          </button>
        </div>
      </article>
    </section>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-height: 100%;
}

.hero {
  position: relative;
  display: flex;
  gap: 24px;
  align-items: flex-end;
  justify-content: space-between;
  padding: 32px 34px;
  overflow: hidden;
  color: #ffffff;
  background:
    radial-gradient(circle at 82% 8%, rgb(46 123 234 / 20%), transparent 32%),
    radial-gradient(circle at 8% 100%, rgb(33 140 135 / 24%), transparent 36%),
    linear-gradient(140deg, #152a46 0%, #18304f 58%, #1c3c64 100%);
  border-radius: var(--radius-xl);
  box-shadow: 0 30px 70px -52px rgb(23 36 31 / 70%);
}

.hero::before {
  position: absolute;
  inset: 0;
  content: '';
  background-image:
    linear-gradient(rgb(255 255 255 / 3%) 1px, transparent 1px),
    linear-gradient(90deg, rgb(255 255 255 / 3%) 1px, transparent 1px);
  background-size: 56px 56px;
  mask-image: linear-gradient(90deg, #000, transparent 72%);
}

.hero::after {
  position: absolute;
  top: -110px;
  right: 14%;
  width: 260px;
  height: 260px;
  content: '';
  border: 1px solid rgb(255 255 255 / 8%);
  border-radius: 50%;
  box-shadow:
    0 0 0 34px rgb(255 255 255 / 3%),
    0 0 0 68px rgb(248 241 230 / 2%);
}

.hero__content,
.hero__stats {
  position: relative;
  z-index: 1;
}

.hero__content {
  flex: 1;
  min-width: 0;
  max-width: 640px;
}

.hero__eyebrow {
  margin: 0 0 12px;
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.18em;
  color: var(--accent-200);
}

.hero__title {
  margin: 0;
  font-size: clamp(28px, 2.6vw, 38px);
  font-weight: 600;
  line-height: 1.25;
  letter-spacing: 0.02em;
}

.hero__desc {
  margin: 12px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: rgb(255 255 255 / 62%);
}

.hero__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  margin-top: 24px;
}

.hero__action {
  display: inline-flex;
  gap: 7px;
  align-items: center;
  height: 36px;
  padding: 0 16px;
  font-family: var(--font-sans);
  font-size: 12.5px;
  font-weight: 500;
  color: var(--ink-950);
  cursor: pointer;
  background: #eaf2ff;
  border: 1px solid #eaf2ff;
  border-radius: 9px;
  transition:
    background-color 0.16s ease,
    border-color 0.16s ease;
}

.hero__action:hover {
  background: #f3f7ff;
  border-color: #f3f7ff;
}

.hero__action.is-ghost {
  color: #ffffff;
  background: transparent;
  border-color: rgb(255 255 255 / 24%);
}

.hero__action.is-ghost:hover {
  background: rgb(255 255 255 / 8%);
  border-color: rgb(255 255 255 / 38%);
}

.hero__updated {
  margin-left: 4px;
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.06em;
  color: rgb(255 255 255 / 36%);
}

.hero__stats {
  display: flex;
  flex: 0 0 auto;
  gap: 22px;
  padding-bottom: 6px;
}

.hero__stat {
  display: flex;
  flex-direction: column;
  min-width: 64px;
}

.hero__stat span {
  font-size: 11px;
  color: rgb(255 255 255 / 48%);
}

.hero__stat strong {
  margin-top: 3px;
  font-family: var(--font-display);
  font-size: 30px;
  font-weight: 600;
  line-height: 1.1;
  color: #ffffff;
}

.hero__stat small {
  margin-top: 2px;
  font-size: 10px;
  color: rgb(255 255 255 / 40%);
}

.hero__watermark {
  position: absolute;
  right: -12px;
  bottom: -28px;
  font-family: var(--font-display);
  font-size: 100px;
  font-weight: 700;
  line-height: 1;
  color: rgb(255 255 255 / 3%);
  letter-spacing: 0.02em;
  pointer-events: none;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.metric-card {
  position: relative;
  padding: 19px 20px 17px;
  overflow: hidden;
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.metric-card::before {
  position: absolute;
  top: 0;
  left: 20px;
  width: 34px;
  height: 3px;
  content: '';
  background: var(--metric-accent);
  border-radius: 0 0 3px 3px;
}

.metric-card--accent {
  --metric-accent: var(--accent-500);
  --metric-soft: var(--accent-100);
  --metric-ink: var(--accent-700);
}

.metric-card--pine {
  --metric-accent: var(--pine-600);
  --metric-soft: var(--pine-100);
  --metric-ink: var(--pine-700);
}

.metric-card--gold {
  --metric-accent: var(--gold-600);
  --metric-soft: var(--gold-100);
  --metric-ink: var(--gold-600);
}

.metric-card--slate {
  --metric-accent: var(--slate-600);
  --metric-soft: var(--slate-100);
  --metric-ink: var(--slate-600);
}

.metric-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.metric-card__index {
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.12em;
  color: var(--ink-300);
}

.metric-card__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  font-size: 16px;
  color: var(--metric-ink);
  background: var(--metric-soft);
  border-radius: 9px;
}

.metric-card__label {
  margin-top: 13px;
  font-size: 12.5px;
  color: var(--ink-500);
}

.metric-card__value {
  margin-top: 2px;
  font-family: var(--font-display);
  font-size: 38px;
  font-weight: 600;
  line-height: 1.12;
  letter-spacing: 0.01em;
  color: var(--ink-950);
}

.metric-card__foot {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
  padding-top: 11px;
  border-top: 1px solid var(--line);
}

.metric-card__subtitle {
  font-size: 10.5px;
  color: var(--ink-400);
}

.metric-card__change {
  display: inline-flex;
  flex: 0 0 auto;
  gap: 2px;
  align-items: center;
  font-family: var(--font-mono);
  font-size: 10.5px;
  font-weight: 600;
}

.metric-card__change.is-up {
  color: #3f7a5c;
}

.metric-card__change.is-down {
  color: #d94b62;
}

.metric-card__change.is-flat {
  color: var(--ink-400);
}

.overview-grid,
.split-grid,
.bottom-grid {
  display: grid;
  gap: 16px;
}

.overview-grid {
  grid-template-columns: minmax(0, 1.72fr) minmax(300px, 1fr);
}

.split-grid,
.bottom-grid {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.panel {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 20px 22px;
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.panel__head {
  display: flex;
  flex: 0 0 auto;
  gap: 16px;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 8px;
}

.panel__title {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 0.01em;
  color: var(--ink-950);
}

.panel__hint {
  margin: 3px 0 0;
  font-size: 11px;
  color: var(--ink-400);
}

.panel__stamp {
  flex: 0 0 auto;
  padding: 4px 8px;
  font-family: var(--font-mono);
  font-size: 8px;
  letter-spacing: 0.1em;
  color: var(--ink-400);
  background: var(--paper-100);
  border-radius: 5px;
}

.panel__link,
.panel__more {
  display: inline-flex;
  flex: 0 0 auto;
  gap: 4px;
  align-items: center;
  padding: 0;
  font-family: var(--font-sans);
  font-size: 11px;
  color: var(--accent-600);
  cursor: pointer;
  background: transparent;
  border: none;
}

.panel__link:hover,
.panel__more:hover {
  color: var(--accent-700);
}

.chart {
  width: 100%;
}

.chart--trend {
  height: 286px;
}

.chart--status {
  width: 52%;
  height: 230px;
}

.chart--file {
  height: 286px;
}

.status-layout {
  display: flex;
  gap: 8px;
  align-items: center;
}

.status-legend {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.status-legend__row {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 6px 6px;
  font-size: 11.5px;
  border-radius: 6px;
}

.status-legend__row:hover {
  background: var(--paper-100);
}

.status-legend__dot {
  flex: 0 0 auto;
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.status-legend__label {
  flex: 1;
  color: var(--ink-600);
  white-space: nowrap;
}

.status-legend__value {
  font-family: var(--font-mono);
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-900);
}

.status-legend__percent {
  width: 28px;
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--ink-300);
  text-align: right;
}

.operation-list {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  gap: 15px;
  padding: 8px 0 4px;
}

.operation-row {
  display: grid;
  grid-template-columns: 7px minmax(64px, 0.9fr) minmax(60px, 1.6fr) 44px 34px;
  gap: 10px;
  align-items: center;
}

.operation-row__dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.operation-row__label {
  font-size: 12px;
  color: var(--ink-600);
}

.operation-row__track {
  height: 6px;
  overflow: hidden;
  background: var(--paper-100);
  border-radius: 999px;
}

.operation-row__bar {
  display: block;
  height: 100%;
  min-width: 2px;
  border-radius: 999px;
  transition: width 0.5s ease;
}

.operation-row__value {
  font-family: var(--font-mono);
  font-size: 12px;
  font-weight: 600;
  color: var(--ink-900);
  text-align: right;
}

.operation-row__value small {
  margin-left: 2px;
  font-family: var(--font-sans);
  font-size: 9px;
  font-weight: 400;
  color: var(--ink-300);
}

.operation-row__percent {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--ink-300);
  text-align: right;
}

.task-list,
.doc-list,
.change-list {
  display: flex;
  flex-direction: column;
  margin: 0 -8px;
}

.task-row,
.doc-row {
  display: flex;
  gap: 12px;
  align-items: center;
  width: 100%;
  padding: 12px 10px;
  font-family: var(--font-sans);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: none;
  border-bottom: 1px solid var(--line);
  border-radius: 8px;
  transition: background-color 0.16s ease;
}

.task-row:last-child,
.doc-row:last-child {
  border-bottom-color: transparent;
}

.task-row:hover,
.doc-row:hover {
  background: var(--paper-100);
}

.task-row__mark {
  flex: 0 0 auto;
  width: 4px;
  height: 30px;
  background: var(--accent-500);
  border-radius: 999px;
}

.task-row__main,
.doc-row__main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.task-row__title,
.doc-row__name {
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink-900);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.task-row__meta,
.doc-row__meta {
  margin-top: 2px;
  overflow: hidden;
  font-size: 10.5px;
  color: var(--ink-400);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.task-row__side,
.doc-row__side {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  gap: 4px;
  align-items: flex-end;
}

.task-row__badge {
  padding: 2px 7px;
  font-size: 9px;
  color: var(--gold-600);
  background: var(--gold-100);
  border-radius: 999px;
}

.task-row__time,
.doc-row__time {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--ink-300);
}

.doc-row__icon {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  font-size: 15px;
  color: var(--accent-600);
  background: var(--accent-100);
  border-radius: 8px;
}

.change-list {
  gap: 2px;
  margin-top: 4px;
}

.change-row {
  display: flex;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 8px;
}

.change-row:hover {
  background: var(--paper-100);
}

.change-row__dot {
  flex: 0 0 auto;
  width: 7px;
  height: 7px;
  margin-top: 6px;
  border-radius: 50%;
}

.change-row__dot.is-positive {
  background: #3f7a5c;
}

.change-row__dot.is-negative {
  background: #d94b62;
}

.change-row__dot.is-pending {
  background: var(--gold-600);
}

.change-row__dot.is-neutral {
  background: var(--slate-600);
}

.change-row__main {
  flex: 1;
  min-width: 0;
}

.change-row__head {
  display: flex;
  gap: 8px;
  align-items: baseline;
  justify-content: space-between;
}

.change-row__action {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--ink-800);
}

.change-row__time {
  font-family: var(--font-mono);
  font-size: 9px;
  color: var(--ink-300);
}

.change-row__doc {
  display: block;
  margin-top: 1px;
  overflow: hidden;
  font-size: 11px;
  color: var(--ink-500);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.change-row__summary {
  margin: 2px 0 0;
  overflow: hidden;
  font-size: 10.5px;
  color: var(--ink-400);
  white-space: nowrap;
  text-overflow: ellipsis;
}

.panel__more {
  align-self: flex-start;
  margin: 10px 10px 2px;
}

.panel__switch {
  display: flex;
  flex: 0 0 auto;
  gap: 2px;
  padding: 2px;
  background: var(--paper-100);
  border-radius: 8px;
}

.panel__switch button {
  padding: 4px 9px;
  font-family: var(--font-sans);
  font-size: 10px;
  color: var(--ink-400);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 6px;
}

.panel__switch button.is-active {
  color: var(--ink-900);
  background: var(--paper-50);
  box-shadow: 0 1px 2px rgb(23 36 31 / 6%);
}

.list-empty {
  margin: 22px 0;
  font-size: 12px;
  color: var(--ink-300);
  text-align: center;
}

@media (max-width: 1180px) {
  .overview-grid,
  .split-grid,
  .bottom-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 1080px) {
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 960px) {
  .hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 28px;
  }

  .hero__stats {
    gap: 24px;
  }

  .hero__watermark {
    display: none;
  }
}

@media (max-width: 620px) {
  .metric-grid {
    grid-template-columns: 1fr;
  }

  .status-layout {
    flex-direction: column;
  }

  .chart--status {
    width: 100%;
  }
}
</style>



