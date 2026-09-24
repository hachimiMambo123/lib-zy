/**
 * 审批流程（模块七）的字典与文案。
 *
 * 取值与后端常量一一对应（AGENTS.md 第 6 节的状态字典），前后端不各造一套码值。
 */

/** wf_approval_task.task_status：1待处理 2已通过 3已驳回 4已转交 5已撤回 6已取消 7已跳过 */
export const WORKFLOW_TASK_STATUS_OPTIONS = [
  { value: 1, label: '待处理' },
  { value: 2, label: '已通过' },
  { value: 3, label: '已驳回' },
  { value: 4, label: '已转交' },
  { value: 5, label: '已撤回' },
  { value: 6, label: '已取消' },
  { value: 7, label: '已跳过' },
] as const

export function workflowTaskStatusLabel(status: number | null | undefined): string {
  return WORKFLOW_TASK_STATUS_OPTIONS.find((item) => item.value === status)?.label ?? '-'
}

/** 任务状态对应的标签颜色：待处理醒目、通过绿色、驳回红色，其余中性 */
export function workflowTaskStatusTagType(status: number | null | undefined): 'primary' | 'success' | 'danger' | 'warning' | 'info' {
  if (status === 1) {
    return 'warning'
  }
  if (status === 2) {
    return 'success'
  }
  if (status === 3) {
    return 'danger'
  }
  return 'info'
}

/** 审核提供方：1本地 2企业微信 3钉钉（本期只产生本地） */
export const APPROVAL_PROVIDER_OPTIONS = [
  { value: 1, label: '本地' },
  { value: 2, label: '企业微信' },
  { value: 3, label: '钉钉' },
] as const

export function approvalProviderLabel(providerType: number | null | undefined): string {
  return APPROVAL_PROVIDER_OPTIONS.find((item) => item.value === providerType)?.label ?? '-'
}

/**
 * 审核动作类型（审批流程页签的「节点」列）。
 *
 * 线上在节点列直接显示英文动作码（APPROVE / CREATE / SUBMIT），本项目全站字典都译成中文，
 * 这里按同一套动作码给中文文案，差异已记录在 docs/页面清单.md。
 */
const APPROVAL_ACTION_LABELS: Record<string, string> = {
  CREATE: '创建审核实例',
  SUBMIT: '提交审核',
  APPROVE: '审批通过',
  REJECT: '审批驳回',
  RECALL: '撤回',
  CALLBACK: '平台回调',
  SYNC: '同步',
  CLOSE: '关闭',
  ERROR: '异常',
}

export function approvalActionTypeLabel(actionType: string | null | undefined): string {
  if (!actionType) {
    return '-'
  }
  return APPROVAL_ACTION_LABELS[actionType] ?? actionType
}

/** wf_approval_instance.status：1待提交 2提交中 3审核中 4已通过 5已驳回 6已撤回 7已关闭 8异常 */
const APPROVAL_INSTANCE_STATUS_LABELS: Record<string, string> = {
  '1': '待提交',
  '2': '提交中',
  '3': '审核中',
  '4': '已通过',
  '5': '已驳回',
  '6': '已撤回',
  '7': '已关闭',
  '8': '异常',
}

/** 审批流程页签的「结果」列：动作后的实例状态（后端以字符串下发，取值见字典） */
export function approvalInstanceStatusLabel(status: string | null | undefined): string {
  if (!status) {
    return '-'
  }
  return APPROVAL_INSTANCE_STATUS_LABELS[status] ?? status
}
