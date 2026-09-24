package com.twd.doccenter.common.constant;

/**
 * 审核动作来源字典：{@code wf_approval_log.action_source}（AGENTS.md 第 6 节）。
 *
 * <p>本项目的全程动作都由本地用户在页面上发起，因此只写 {@link #MANUAL}（人工操作）；
 * {@link #SYSTEM} 留给系统内部动作（如自动创建实例的第一步），
 * {@link #CALLBACK}、{@link #SCHEDULED} 属于外部平台场景，不产生。
 */
public final class ApprovalActionSource {

    /** 系统内部 */
    public static final int SYSTEM = 1;

    /** 人工操作 */
    public static final int MANUAL = 2;

    /** 外部平台回调 */
    public static final int CALLBACK = 3;

    /** 定时同步 */
    public static final int SCHEDULED = 4;

    private ApprovalActionSource() {
    }
}
