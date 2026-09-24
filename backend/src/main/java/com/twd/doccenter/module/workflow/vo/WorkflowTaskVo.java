package com.twd.doccenter.module.workflow.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审批任务列表的一行（需求 M07-001）。
 *
 * <p>列与线上审批任务页逐项对齐：业务单号、业务标题、文档名称、版本号、发起人、
 * 审核提供方、任务状态、分配时间、完成时间；另外带出文档ID与版本ID，
 * 供前端跳转到文档详情与弹窗里的预览下载使用。
 */
@Data
public class WorkflowTaskVo {

    /** 任务ID */
    private Long id;

    /** 业务审核主记录ID */
    private Long businessRecordId;

    /** 审核实例ID */
    private Long approvalInstanceId;

    /** 业务类型（如 DOC_VERSION_PUBLISH） */
    private String businessType;

    /** 业务单号（文档编号） */
    private String businessNo;

    /** 业务标题（文档名称 + 版本号） */
    private String businessTitle;

    /** 文档ID */
    private Long documentId;

    /** 文档编号 */
    private String docNo;

    /** 文档名称 */
    private String docName;

    /** 版本ID */
    private Long versionId;

    /** 版本号 */
    private String versionNo;

    /** 发起人ID */
    private Long starterUserId;

    /** 发起人姓名 */
    private String starterName;

    /** 审核提供方：1本地 2企业微信 3钉钉 */
    private Integer providerType;

    /** 任务状态：1待处理 2已通过 3已驳回 4已转交 5已撤回 6已取消 7已跳过 */
    private Integer taskStatus;

    /** 节点名称（当前节点） */
    private String nodeName;

    /** 任务分配时间 */
    private LocalDateTime assignedAt;

    /** 任务完成时间 */
    private LocalDateTime finishedAt;
}
