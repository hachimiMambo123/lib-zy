/**
 * 七、审批流程（仅本地审批）：审批任务列表、任务处理、任务刷新与状态标识。
 *
 * <p>相关表：{@code wf_business_record}、{@code wf_approval_instance}、{@code wf_approval_task}、
 * {@code wf_approval_log}。本期只用 {@code provider_type = 1}（本地审批），
 * 外部的 {@code wf_provider_config}、{@code wf_approval_event} 不在范围内。
 *
 * <p>实现要点：发起审批依赖唯一索引 {@code uk_wf_business_record_active} 兜底，
 * 捕获冲突后提示"已有进行中的审核"，不要只在应用层先查后写；驳回必须填审批意见；
 * 每个动作都要写 {@code wf_approval_log} 且前后状态不得留空；
 * {@code wf_approval_instance.version}、{@code wf_approval_task.version} 是乐观锁字段。
 */
package com.twd.doccenter.module.workflow;
