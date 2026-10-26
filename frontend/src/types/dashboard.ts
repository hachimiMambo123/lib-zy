/**
 * 首页工作台接口类型，与后端 VO 对应。
 */

/** 一个指标卡片 */
export interface DashboardMetric {
  /** 卡片数值 */
  value: number
  /** 辅助说明 */
  subtitle: string
  /** 环比百分比：正数增长、负数下降、0 持平 */
  changePercent: number
}

/** 各类型文件数量 */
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

/** 操作类型分布 */
export interface OperationTypeCount {
  label: string
  count: number
}

/** 文档状态分布 */
export interface DashboardStatusCount {
  status: number
  label: string
  count: number
}

/** 待办审批任务 */
export interface DashboardPendingTask {
  id: number
  businessNo: string
  businessTitle: string
  docName: string
  versionNo: string
  starterName: string
  assignedAt: string
}

/** 最近更新的文档 */
export interface DashboardRecentDocument {
  id: number
  docNo: string
  docName: string
  status: number
  categoryName: string
  ownerName: string
  latestVersionNo: string
  updatedAt: string
}

/** 最近文档动态 */
export interface DashboardChange {
  id: number
  documentId: number
  docName: string
  changeType: string
  changeSummary: string
  operatorName: string
  createdAt: string
}

/** 首页全部数据 */
export interface DashboardData {
  operationFlow: DashboardMetric
  documentTotal: DashboardMetric
  dailyUpload: DashboardMetric
  dailyApproval: DashboardMetric
  fileTypeCounts: FileTypeCount[]
  trend: TrendPoint[]
  operationTypes: OperationTypeCount[]
  statusCounts: DashboardStatusCount[]
  pendingTasks: DashboardPendingTask[]
  pendingTaskTotal: number
  recentDocuments: DashboardRecentDocument[]
  recentChanges: DashboardChange[]
}
