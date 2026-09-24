package com.twd.doccenter.module.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审核实例（{@code wf_approval_instance}）：一次"提交"对应一个实例。
 *
 * <p>被驳回后重新提交会新建实例（保留上一次的记录便于追溯），主记录上的
 * {@code current_instance_id} / {@code latest_instance_id} 跟着指向新实例。
 * {@code instance_no}、{@code request_id} 都是唯一索引：前者是业务可读编号，后者用于幂等识别。
 *
 * <p>{@code current_approver_ids} / {@code current_approver_names} 存**候选审核人**
 * （发起时按文档权限规则算出来的"可审核"主体展开成的人），只作摘要展示，
 * 不参与权限判定——权限判定每次都按当前的文档权限规则重算（见 {@code DocumentAccessService}）。
 *
 * <p>外部平台的列（{@code external_*}、{@code submit_payload_text}、{@code submit_response_text}、
 * {@code detail_payload_text}、{@code callback_payload_text}、{@code error_*}、
 * {@code last_sync_at}、{@code starter_platform_user_id} 等）本期为 NULL：只做本地审核。
 */
@Data
@TableName("wf_approval_instance")
public class WorkflowApprovalInstance {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务审核主记录ID */
    private Long businessRecordId;

    /** 系统内部审核实例编号 */
    private String instanceNo;

    /** 发起审核幂等请求ID */
    private String requestId;

    /** 审核模式：1本地审核 2外部审批平台 3免审直发 */
    private Integer approvalMode;

    /** 审核提供方：1本地 2企业微信 3钉钉 */
    private Integer providerType;

    /** 平台配置ID，外部审批时使用（本期为 NULL） */
    private Long providerConfigId;

    /** 审核实例状态：1待提交 2提交中 3审核中 4已通过 5已驳回 6已撤回 7已关闭 8异常 */
    private Integer status;

    /** 提交状态：1未提交 2提交中 3提交成功 4提交失败 */
    private Integer submitStatus;

    /** 发起人ID */
    private Long starterUserId;

    /** 发起人姓名 */
    private String starterName;

    /** 当前审核人本地ID列表，逗号分隔，仅摘要展示 */
    private String currentApproverIds;

    /** 当前审核人姓名列表，逗号分隔，仅摘要展示 */
    private String currentApproverNames;

    /** 最终处理人ID */
    private Long finalApproverId;

    /** 最终处理人姓名 */
    private String finalApproverName;

    /** 发起说明 */
    private String startReason;

    /** 最终审核意见摘要 */
    private String approvalComment;

    /** 发起时平台配置快照JSON字符串 */
    private String configSnapshotText;

    /** 扩展字段JSON字符串 */
    private String extendText;

    /** 提交审核时间 */
    private LocalDateTime startedAt;

    /** 审核结束时间 */
    private LocalDateTime finishedAt;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;

    /** 乐观锁版本号：带上读到的值更新，影响行数为 0 说明实例被并发改过 */
    @Version
    private Long version;
}
