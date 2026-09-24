package com.twd.doccenter.common.constant;

/**
 * 审核操作人类型字典：{@code wf_approval_log.operator_type}（AGENTS.md 第 6 节）。
 *
 * <p>本地审核的操作人都是登录用户，写 {@link #USER}；{@link #SYSTEM} 是系统自动动作，
 * {@link #PLATFORM} 是外部平台，本项目不产生（枚举保持一致，便于后续按同一取值查询）。
 */
public final class ApprovalOperatorType {

    /** 用户 */
    public static final int USER = 1;

    /** 系统 */
    public static final int SYSTEM = 2;

    /** 平台 */
    public static final int PLATFORM = 3;

    private ApprovalOperatorType() {
    }
}
