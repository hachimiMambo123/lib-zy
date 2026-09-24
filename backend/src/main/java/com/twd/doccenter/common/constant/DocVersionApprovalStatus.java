package com.twd.doccenter.common.constant;

/**
 * 版本审批状态字典：{@code doc_version.approval_status}（AGENTS.md 第 6 节的数据模型）。
 *
 * <p>与 {@code doc_version.status} 配合使用：版本状态说明"这份文件现在能不能用"，
 * 审批状态说明"审批这一关走到哪了"。审批通过但尚未发布时，版本状态是草稿、审批状态是
 * {@link #APPROVED} —— 这样页面上一眼能看出"已审待发布"与"刚上传还没提交过"的区别，
 * 不必为了表达它新增字典值。
 */
public final class DocVersionApprovalStatus {

    /** 无需审批 */
    public static final int NOT_REQUIRED = 0;

    /** 待审批 */
    public static final int PENDING = 1;

    /** 审批通过 */
    public static final int APPROVED = 2;

    /** 审批驳回 */
    public static final int REJECTED = 3;

    private DocVersionApprovalStatus() {
    }
}
