package com.twd.doccenter.common.constant;

/**
 * 审核提供方字典：{@code wf_business_record.provider_type} / {@code wf_approval_task.provider_type}
 * （AGENTS.md 第 6 节）。
 *
 * <p>本期只写 {@link #LOCAL}：外部审批平台（企业微信 / 钉钉）连同 {@code wf_provider_config}、
 * {@code wf_approval_event} 都是范围外内容，不实现也不预留。
 */
public final class ApprovalProviderType {

    /** 本地审核 */
    public static final int LOCAL = 1;

    /** 企业微信 */
    public static final int WECOM = 2;

    /** 钉钉 */
    public static final int DINGTALK = 3;

    private ApprovalProviderType() {
    }
}
