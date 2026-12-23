package com.twd.doccenter.module.workflow.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审批任务详情（「审核任务详情」弹窗）：
 * 审批任务信息 + 文档版本信息 + 附件 + 审核操作。
 *
 * <p>四个分区与弹窗一一对应：
 * <ol>
 *   <li>任务信息：业务单号、业务标题、业务类型、审核提供方、发起人、任务状态、申请说明、分配/完成时间；</li>
 *   <li>文档版本信息：文档编号、文档名称、版本号、分类、负责人、部门、变更说明；</li>
 *   <li>附件：版本文件（文件名、后缀、大小），前端用文件服务取预览/下载链接；</li>
 *   <li>审核操作：{@code canApprove} 决定按钮是否可用（服务端算出来的，不靠前端猜），
 *       已完成任务的审批意见回显在 {@code commentText}。</li>
 * </ol>
 */
@Data
public class WorkflowTaskDetailVo {

    /** 任务ID */
    private Long id;

    /** 业务审核主记录ID */
    private Long businessRecordId;

    /** 业务类型（如 DOC_VERSION_PUBLISH） */
    private String businessType;

    /** 业务单号（文档编号） */
    private String businessNo;

    /** 业务标题（文档名称 + 版本号） */
    private String businessTitle;

    /** 审核提供方：1本地 2企业微信 3钉钉 */
    private Integer providerType;

    /** 业务审核状态：1待发起 2审核中 3已通过 4已驳回 5已撤回 6已关闭 7异常 */
    private Integer businessStatus;

    /** 发起人ID */
    private Long starterUserId;

    /** 发起人姓名 */
    private String starterName;

    /** 任务状态：1待处理 2已通过 3已驳回 4已转交 5已撤回 6已取消 7已跳过 */
    private Integer taskStatus;

    /** 节点名称 */
    private String nodeName;

    /** 申请说明 */
    private String applyReason;

    /** 审批意见（已完成任务的回显） */
    private String commentText;

    /** 任务分配时间 */
    private LocalDateTime assignedAt;

    /** 任务完成时间 */
    private LocalDateTime finishedAt;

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

    /** 分类名称 */
    private String categoryName;

    /** 负责人姓名 */
    private String ownerName;

    /** 归属部门名称 */
    private String deptName;

    /** 版本变更说明 */
    private String changeSummary;

    /** 附件文件ID（版本原文件） */
    private Long fileId;

    /** 附件文件名 */
    private String fileName;

    /** 附件后缀名 */
    private String fileExt;

    /** 附件大小（字节） */
    private Long fileSize;

    /** 当前登录用户能否处理这条任务（待处理 + 对该文档有审核权限；超管恒为真） */
    private Boolean canApprove;

    /** 当前用户是否有资格对该演示文档生成 AI 审核辅助（待处理且有审核权限） */
    private Boolean canAiReview;

    /** 当前环境是否已启用并配置好模型服务 */
    private Boolean aiReviewEnabled;
}
