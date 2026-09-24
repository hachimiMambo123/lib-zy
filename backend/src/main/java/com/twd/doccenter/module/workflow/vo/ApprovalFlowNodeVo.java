package com.twd.doccenter.module.workflow.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审批流转节点（文档详情「审批流程」页签的节点表一行，来源 {@code wf_approval_log}）。
 *
 * <p>五列与线上一致：节点、审批人、结果、审批时间、意见。
 * 节点取动作类型（{@code CREATE} / {@code SUBMIT} / {@code APPROVE} / {@code REJECT}），
 * 结果取动作后的实例状态（1待提交 2提交中 3审核中 4已通过 5已驳回…），
 * 两者都由前端按字典翻译成中文。
 */
@Data
public class ApprovalFlowNodeVo {

    /** 动作类型：CREATE 创建 / SUBMIT 提交 / APPROVE 通过 / REJECT 驳回 */
    private String actionType;

    /** 操作人姓名 */
    private String operatorName;

    /** 动作后的状态（实例状态字典：1待提交 2提交中 3审核中 4已通过 5已驳回…） */
    private String afterStatus;

    /** 动作发生时间 */
    private LocalDateTime createdAt;

    /** 意见或备注 */
    private String commentText;
}
