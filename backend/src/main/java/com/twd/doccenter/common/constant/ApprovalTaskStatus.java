package com.twd.doccenter.common.constant;

/**
 * 审核任务状态字典：{@code wf_approval_task.task_status}（AGENTS.md 第 6 节）。
 *
 * <p>本次实现只产生 {@link #PENDING} 待处理 → {@link #APPROVED} 已通过 / {@link #REJECTED} 已驳回；
 * 需求 M07-004 的"任务状态分为待处理、已通过、已驳回"就是这三个取值
 * （线上筛选下拉里另外列出了已转交 / 已撤回 / 已取消 / 已跳过，属于审批平台的能力，本项目不产生）。
 */
public final class ApprovalTaskStatus {

    /** 待处理 */
    public static final int PENDING = 1;

    /** 已通过 */
    public static final int APPROVED = 2;

    /** 已驳回 */
    public static final int REJECTED = 3;

    /** 已转交 */
    public static final int TRANSFERRED = 4;

    /** 已撤回 */
    public static final int RECALLED = 5;

    /** 已取消 */
    public static final int CANCELED = 6;

    /** 已跳过 */
    public static final int SKIPPED = 7;

    private ApprovalTaskStatus() {
    }
}
