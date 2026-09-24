package com.twd.doccenter.common.constant;

/**
 * 业务审核状态字典：{@code wf_business_record.status}（AGENTS.md 第 6 节）。
 *
 * <p>合法流转（服务端逐一校验）：
 * <pre>
 *   1 待发起 --提交--> 2 审核中 --通过--> 3 已通过
 *                       2 审核中 --驳回--> 4 已驳回 --重新提交--> 2 审核中
 * </pre>
 *
 * <p>字典里的 {@code 5 已撤回}、{@code 6 已关闭}、{@code 7 异常} 本项目不产生：
 * 撤回在线上菜单里没有任何入口（只有「审批通过」「审批驳回」两个按钮），
 * 已关闭与异常属于外部平台回调与失败补偿（范围外）。字典保持完整，但不实现入口。
 *
 * <p><b>活动记录的判定</b>：状态 1、2 属于"进行中"，表上的生成列
 * {@code active_business_id} 只在状态为 1、2 时等于 {@code business_id}，配合唯一索引
 * {@code uk_wf_business_record_active} 保证"同一业务对象同时只允许一个进行中审核"。
 * 也就是说 4 已驳回 / 5 已撤回 的记录可以重新提交，不违反唯一索引。
 */
public final class BusinessRecordStatus {

    /** 待发起 */
    public static final int PENDING_START = 1;

    /** 审核中 */
    public static final int IN_PROGRESS = 2;

    /** 已通过 */
    public static final int APPROVED = 3;

    /** 已驳回 */
    public static final int REJECTED = 4;

    /** 已撤回 */
    public static final int RECALLED = 5;

    /** 已关闭 */
    public static final int CLOSED = 6;

    /** 异常 */
    public static final int ERROR = 7;

    private BusinessRecordStatus() {
    }
}
