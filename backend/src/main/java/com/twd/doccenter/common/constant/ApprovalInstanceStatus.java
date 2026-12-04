package com.twd.doccenter.common.constant;

/**
 * 审核实例状态字典：{@code wf_approval_instance.status}。
 *
 * <p>本地审核的取值路径：{@link #PENDING_SUBMIT} 待提交 --提交--> {@link #IN_PROGRESS} 审核中
 * --通过--> {@link #APPROVED} 已通过 / --驳回--> {@link #REJECTED} 已驳回。
 *
 * <p>{@link #SUBMITTING}、{@link #RECALLED}、{@link #CLOSED}、{@link #ERROR} 与业务记录状态同理，
 * 属于外部平台提交中 / 撤回 / 关闭 / 异常这几类本系统不产生的取值。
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

    /**
     * 实例状态码对应的业务文案，供文档详情「审批流程」页签的结果列展示。
     *
     * @param status 实例状态码，允许为 null（按未知处理）
     * @return 中文文案；无法识别的取值原样返回数字字符串，便于排查脏数据
     */
    public static String label(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case PENDING_SUBMIT -> "待提交";
            case SUBMITTING -> "提交中";
            case IN_PROGRESS -> "审核中";
            case APPROVED -> "已通过";
            case REJECTED -> "已驳回";
            case RECALLED -> "已撤回";
            case CLOSED -> "已关闭";
            case ERROR -> "异常";
            default -> String.valueOf(status);
        };
    }

    private ApprovalInstanceStatus() {
    }
}
