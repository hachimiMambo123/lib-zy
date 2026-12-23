import type { PageResult } from '@/types/api'
import type {
  ApprovalOpinionPayload,
  AiReviewResult,
  WorkflowTaskDetail,
  WorkflowTaskQuery,
  WorkflowTaskRow,
} from '@/types/workflow'
import { get, post } from '@/api/request'

/**
 * 审批任务接口（模块七，需求 M07-001 ~ M07-004）。
 *
 * 权限标识与「审批流程」菜单一致：查看 `workflow:task:view`、
 * 通过 `workflow:instance:approve`、驳回 `workflow:instance:reject`。
 * 任务刷新（M07-003）就是重新调用列表接口，没有单独的刷新接口。
 *
 * 文档侧的「提交审核」与「审批流程」页签挂在文档接口下，见 `api/document.ts`。
 */

/** 审批任务分页查询 */
export function pageWorkflowTasks(query: WorkflowTaskQuery): Promise<PageResult<WorkflowTaskRow>> {
  return get<PageResult<WorkflowTaskRow>>('/workflow/tasks', { ...query })
}

/** 审批任务详情（弹窗：任务信息 + 文档版本信息 + 附件 + 我能不能处理） */
export function getWorkflowTask(id: number): Promise<WorkflowTaskDetail> {
  return get<WorkflowTaskDetail>(`/workflow/tasks/${id}`)
}

/** 审批通过（意见可选） */
export function approveWorkflowTask(id: number, payload: ApprovalOpinionPayload = {}): Promise<void> {
  return post<void>(`/workflow/tasks/${id}/approve`, payload)
}

/** 审批驳回（意见必填，服务端强制） */
export function rejectWorkflowTask(id: number, payload: ApprovalOpinionPayload): Promise<void> {
  return post<void>(`/workflow/tasks/${id}/reject`, payload)
}

/** 按需分析待处理审批任务所关联的演示文件 */
export function aiReviewWorkflowTask(id: number): Promise<AiReviewResult> {
  return post<AiReviewResult>(`/workflow/tasks/${id}/ai-review`, undefined, { silent: true })
}
