package com.twd.doccenter.common.constant;

/**
 * 提交状态字典：{@code wf_approval_instance.submit_status}（AGENTS.md 第 6 节）。
 *
 * <p>本地审核没有"提交到外部平台"这一步，创建实例即视为提交成功
 * （{@link #SUCCESS}）；{@link #NOT_SUBMITTED}、{@link #SUBMITTING}、{@link #FAILED}
 * 是给外部审批平台预留的取值，本项目不产生。
 */
public final class ApprovalSubmitStatus {

    /** 未提交 */
    public static final int NOT_SUBMITTED = 1;

    /** 提交中 */
    public static final int SUBMITTING = 2;

    /** 提交成功 */
    public static final int SUCCESS = 3;

    /** 提交失败 */
    public static final int FAILED = 4;

    private ApprovalSubmitStatus() {
    }
}
