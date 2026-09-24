package com.twd.doccenter.common.constant;

/**
 * 审核模式字典：{@code wf_business_record.approval_mode} / {@code wf_approval_instance.approval_mode}
 * （AGENTS.md 第 6 节）。
 *
 * <p>取值来自系统配置 {@code workflow.approval.globalSetting} 的 {@code approvalMode}。
 * 本期只实现 {@link #LOCAL} 本地审核：外部审批平台属于范围外（AGENTS.md 第 2 节），
 * 免审直发（跳过审批直接发布）线上没有入口可对照，一并在提交时明确拒绝并说明原因。
 */
public final class ApprovalMode {

    /** 本地审核 */
    public static final int LOCAL = 1;

    /** 外部审批平台 */
    public static final int EXTERNAL_PLATFORM = 2;

    /** 免审直发 */
    public static final int AUTO_PUBLISH = 3;

    private ApprovalMode() {
    }
}
