/**
 * 审批流程（模块七）相关的接口类型，与后端 VO / DTO 一一对应。
 *
 * 只放审批任务与审批流转的类型；文档详情「审批流程」页签的返回值也在这里
 * （它是审批模块提供的数据，挂在文档详情页上展示）。
 */

/** 审批任务列表行（后端 WorkflowTaskVo） */
export interface WorkflowTaskRow {
  id: number
  businessRecordId: number
  approvalInstanceId: number
  /** 业务类型，本期只有 DOC_VERSION_PUBLISH */
  businessType: string
  /** 业务单号（文档编号） */
  businessNo: string | null
  /** 业务标题（文档名称 + 版本号） */
  businessTitle: string
  documentId: number | null
  docNo: string | null
  docName: string | null
  versionId: number | null
  versionNo: string | null
  starterUserId: number | null
  starterName: string | null
  /** 1本地 2企业微信 3钉钉 */
  providerType: number
  /** 1待处理 2已通过 3已驳回 4已转交 5已撤回 6已取消 7已跳过 */
  taskStatus: number
  /** 节点名称 */
  nodeName: string | null
  assignedAt: string | null
  finishedAt: string | null
}

/** 审批任务查询条件 */
export interface WorkflowTaskQuery {
  pageNum: number
  pageSize: number
  /** 业务单号 / 业务标题 / 文档名称，三者任一模糊匹配 */
  keyword?: string
  taskStatus?: number | null
  /** 业务类型（文本，如 DOC_VERSION_PUBLISH） */
  businessType?: string
  /** 排序列：businessNo / assignedAt / finishedAt（保持一致，只有这三列可排） */
  sortField?: string
  /** 排序方向：asc / desc */
  sortOrder?: string
}

/** 审批任务详情（后端 WorkflowTaskDetailVo，也是「审核任务详情」弹窗的数据） */
export interface WorkflowTaskDetail {
  id: number
  businessRecordId: number
  businessType: string
  businessNo: string | null
  businessTitle: string
  /** 1本地 2企业微信 3钉钉 */
  providerType: number
  /** 1待发起 2审核中 3已通过 4已驳回 5已撤回 6已关闭 7异常 */
  businessStatus: number
  starterUserId: number | null
  starterName: string | null
  /** 1待处理 2已通过 3已驳回 4已转交 5已撤回 6已取消 7已跳过 */
  taskStatus: number
  nodeName: string | null
  applyReason: string | null
  commentText: string | null
  assignedAt: string | null
  finishedAt: string | null
  documentId: number | null
  docNo: string | null
  docName: string | null
  versionId: number | null
  versionNo: string | null
  categoryName: string | null
  ownerName: string | null
  deptName: string | null
  changeSummary: string | null
  fileId: number | null
  fileName: string | null
  fileExt: string | null
  fileSize: number | null
  /** 当前登录用户能否处理这条任务（服务端算出来的） */
  canApprove: boolean
  canAiReview: boolean
  aiReviewEnabled: boolean
}

/** 提交审核入参 */
export interface SubmitApprovalPayload {
  applyReason?: string
}

/** 审批处理入参（驳回时 comment 必填，前端与服务端同一套规则） */
export interface ApprovalOpinionPayload {
  comment?: string
}

/** 文档详情「审批流程」页签的版本筛选项 */
export interface ApprovalVersionOption {
  versionId: number
  versionNo: string
  isCurrent: number | null
}

/** 审批流转节点（节点表一行） */
export interface ApprovalFlowNode {
  /** CREATE 创建 / SUBMIT 提交 / APPROVE 通过 / REJECT 驳回 / CLOSE 关闭 */
  actionType: string
  operatorName: string | null
  /** 动作后的实例状态：1待提交 2提交中 3审核中 4已通过 5已驳回 6已撤回 7已关闭 8异常 */
  afterStatus: string | null
  createdAt: string | null
  commentText: string | null
}

/** 文档详情「审批流程」页签数据 */
export interface ApprovalFlow {
  documentId: number
  /** 文档状态：1草稿 2待审核 3已发布 4已作废 5已归档 */
  documentStatus: number
  versions: ApprovalVersionOption[]
  versionId: number | null
  flowName: string | null
  currentNode: string | null
  nodes: ApprovalFlowNode[]
}

/** 审批辅助分析结果（仅作为参考，不替代审批意见） */
export interface AiReviewResult {
  summary: string
  hints: Array<{ text: string; evidence: string; location: string }>
}
