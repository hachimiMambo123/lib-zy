package com.twd.doccenter.common.constant;

/**
 * 审核动作类型字典：{@code wf_approval_log.action_type}（AGENTS.md 第 6 节）。
 *
 * <p>这些取值同时是文档详情「审批流程」页签里节点表的取值口径：线上每完成一步就写一条日志，
 * 节点列直接显示动作码（本项目在页面上译成中文，见 {@code docs/页面清单.md} 的差异说明）。
 *
 * <p>本项目产生的只有 {@link #CREATE}、{@link #SUBMIT}、{@link #APPROVE}、{@link #REJECT}；
 * {@link #RECALL}、{@link #CALLBACK}、{@link #SYNC}、{@link #CLOSE}、{@link #ERROR}
 * 属于撤回与外部平台场景，不产生。
 */
public final class ApprovalActionType {

    /** 创建审核实例 */
    public static final String CREATE = "CREATE";

    /** 提交审核 */
    public static final String SUBMIT = "SUBMIT";

    /** 审批通过 */
    public static final String APPROVE = "APPROVE";

    /** 审批驳回 */
    public static final String REJECT = "REJECT";

    /** 撤回 */
    public static final String RECALL = "RECALL";

    /** 外部平台回调 */
    public static final String CALLBACK = "CALLBACK";

    /** 定时同步 */
    public static final String SYNC = "SYNC";

    /** 关闭 */
    public static final String CLOSE = "CLOSE";

    /** 异常 */
    public static final String ERROR = "ERROR";

    private ApprovalActionType() {
    }
}
