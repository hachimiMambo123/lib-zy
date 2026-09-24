/**
 * 首页工作台（模块二）的接口类型，与后端 VO 一一对应。
 */

/** 一个指标卡片 */
export interface DashboardMetric {
  /** 卡片数值 */
  value: number
  /** 辅助说明（副标题） */
  subtitle: string
  /** 环比百分比：正数增长、负数下降、0 持平 */
  changePercent: number
}

/** 各类型文件数量（柱状图的一列） */
export interface FileTypeCount {
  label: string
  count: number
}

/** 近 7 日趋势的一个点 */
export interface TrendPoint {
  /** 横轴标签，形如 9/18 */
  date: string
  uploadCount: number
  accessCount: number
}

/** 操作类型分布的一段 */
export interface OperationTypeCount {
  label: string
  count: number
}

/** 首页全部数据（四个指标 + 三个图表） */
export interface DashboardData {
  operationFlow: DashboardMetric
  documentTotal: DashboardMetric
  dailyUpload: DashboardMetric
  dailyApproval: DashboardMetric
  fileTypeCounts: FileTypeCount[]
  trend: TrendPoint[]
  operationTypes: OperationTypeCount[]
}
