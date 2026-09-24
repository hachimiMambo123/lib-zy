package com.twd.doccenter.common.constant;

/**
 * 审核实例状态字典：{@code wf_approval_instance.status}（AGENTS.md 第 6 节）。
 *
 * <p>本地审核的取值路径：{@link #PENDING_SUBMIT} 待提交 --提交--> {@link #IN_PROGRESS} 审核中
 * --通过--> {@link #APPROVED} 已通过 / --驳回--> {@link #REJECTED} 已驳回。
 *
 * <p>{@link #SUBMITTING}、{@link #RECALLED}、{@link #CLOSED}、{@link #ERROR} 与业务记录状态同理，
 * 属于外部平台提交中 / 撤回 / 关闭 / 异常这几类本项目不产生的取值。
 */
public final class ApprovalInstanceStatus {

    /** 待提交 */
    public static final int PENDING_SUBMIT = 1;

    /** 提交中 */
    public static final int SUBMITTING = 2;

    /** 审核中 */
    public static final int IN_PROGRESS = 3;

    /** 已通过 */
    public static final int APPROVED = 4;

    /** 已驳回 */
    public static final int REJECTED = 5;

    /** 已撤回 */
    public static final int RECALLED = 6;

    /** 已关闭 */
    public static final int CLOSED = 7;

    /** 异常 */
    public static final int ERROR = 8;

    private ApprovalInstanceStatus() {
    }
}
