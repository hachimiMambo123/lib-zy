package com.twd.doccenter.module.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审核动作日志（{@code wf_approval_log}）：申请、提交、通过、驳回的每一步都写一条
 * （需求 M07-008 流程记录、M07-009 追溯依据）。
 *
 * <p>这张表是文档详情「审批流程」页签节点表的数据来源，也是审批留痕的唯一依据：
 * <b>只插入，不更新、不删除</b>；{@code before_status} / {@code after_status} 都不得留空
 * （AGENTS.md 第 7 节），否则追溯时说不清"从哪一步到哪一步"。
 */
@Data
@TableName("wf_approval_log")
public class WorkflowApprovalLog {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务审核主记录ID */
    private Long businessRecordId;

    /** 审核实例ID */
    private Long approvalInstanceId;

    /** 审核任务ID */
    private Long approvalTaskId;

    /** 动作类型：CREATE、SUBMIT、APPROVE、REJECT、RECALL、CALLBACK、SYNC、CLOSE、ERROR */
    private String actionType;

    /** 动作来源：1系统内部 2人工操作 3外部平台回调 4定时同步 */
    private Integer actionSource;

    /** 操作人类型：1用户 2系统 3平台 */
    private Integer operatorType;

    /** 操作人ID */
    private Long operatorUserId;

    /** 操作人姓名 */
    private String operatorName;

    /** 变更前状态值 */
    private String beforeStatus;

    /** 变更后状态值 */
    private String afterStatus;

    /** 动作结果：SUCCESS、FAIL、PASS、REJECT */
    private String actionResult;

    /** 审核意见或备注 */
    private String commentText;

    /** 扩展字段JSON字符串 */
    private String extraText;

    /** 创建时间（数据库默认值维护，日志只插入不改） */
    private LocalDateTime createdAt;
}
