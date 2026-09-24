package com.twd.doccenter.module.workflow.dto;

import lombok.Data;

/**
 * 审批全局配置的取值（系统配置 {@code workflow.approval.globalSetting} 的 JSON 结构）。
 *
 * <p>字段与初始化的默认值逐项对应：
 * <pre>
 * {"approvalEnabled":1,"approvalMode":1,"providerType":1,
 *  "autoPublishAfterApproved":0,"allowRecall":1,"allowResubmitAfterReject":1,"remark":""}
 * </pre>
 *
 * <p>缺省值按"最保守"取：启用审批、本地审核、通过后不自动发布（发布仍是显式动作）；
 * 配置项被删掉或 JSON 读不出来时用这套默认值，不至于让提交审核直接不可用。
 *
 * <p>{@code allowRecall}（是否允许撤回）本期不参与判定，原因见 {@code docs/待办清单.md}：
 * 线上菜单里没有任何撤回入口，本项目不新增线上没有的按钮。
 */
@Data
public class ApprovalGlobalConfig {

    /** 是否启用审批：0否 1是 */
    private Integer approvalEnabled = 1;

    /** 审批模式：1本地审核 2外部审批平台 3免审直发 */
    private Integer approvalMode = 1;

    /** 审批提供方：1本地 2企业微信 3钉钉 */
    private Integer providerType = 1;

    /** 审批通过后是否自动发布版本：0否 1是 */
    private Integer autoPublishAfterApproved = 0;

    /** 是否允许撤回：0否 1是（本期不参与判定） */
    private Integer allowRecall = 1;

    /** 驳回后是否允许重新提交：0否 1是 */
    private Integer allowResubmitAfterReject = 1;

    /** 备注 */
    private String remark;

    /** 是否启用审批 */
    public boolean approvalEnabled() {
        return !Integer.valueOf(0).equals(approvalEnabled);
    }

    /** 审批通过后自动发布 */
    public boolean autoPublishAfterApproved() {
        return Integer.valueOf(1).equals(autoPublishAfterApproved);
    }

    /** 驳回后允许重新提交 */
    public boolean allowResubmitAfterReject() {
        return !Integer.valueOf(0).equals(allowResubmitAfterReject);
    }

    /** 系统配置里记录的原始 JSON，提交时快照到业务单上便于事后追溯 */
    private String rawJson;
}
