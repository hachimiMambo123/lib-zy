package com.twd.doccenter.common.constant;

/**
 * 审核任务状态字典：{@code wf_approval_task.task_status}。
 *
 * <p>本次实现只产生 {@link #PENDING} 待处理 → {@link #APPROVED} 已通过 / {@link #REJECTED} 已驳回；
 * 需求 M07-004 的"任务状态分为待处理、已通过、已驳回"就是这三个取值
 * （筛选下拉里另外列出了已转交 / 已撤回 / 已取消 / 已跳过，属于审批平台的能力，本系统不产生）。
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

    /**
     * 任务状态码对应的业务文案，供审批任务列表与审批留痕记录展示。
     *
     * <p>文案与前端 {@code constants/workflow.ts} 的 WORKFLOW_TASK_STATUS_OPTIONS 保持一致，
     * 前后端共用同一套码值与名称，不允许各造一套。
     *
     * @param status 任务状态码，允许为 null（按未知处理）
     * @return 中文文案；无法识别的取值统一返回「其它状态」
     */
    public static String label(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case PENDING -> "待处理";
            case APPROVED -> "已通过";
            case REJECTED -> "已驳回";
            case TRANSFERRED -> "已转交";
            case RECALLED -> "已撤回";
            case CANCELED -> "已取消";
            case SKIPPED -> "已跳过";
            default -> "其它状态";
        };
    }

    private ApprovalTaskStatus() {
    }
}
