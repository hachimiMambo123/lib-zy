package com.twd.doccenter.module.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审核任务（{@code wf_approval_task}）：实例上的一个待办节点，审批任务列表查的就是它。
 *
 * <p>本期是"单节点本地审核"：提交时创建一条 {@code node_type = APPROVAL} 的待处理任务，
 * {@code approver_user_id} 留空——审核人不是指定给某一个人，而是"谁有该文档的审核权限谁就能处理"
 * （权限判定见 {@code DocumentAccessService}）；处理时把实际处理人、意见与完成时间回填到这条记录上，
 * 因此做完的任务能直接看出谁处理的。
 *
 * <p>{@code version} 是乐观锁字段：两个人同时点通过时，只有一个能成功，另一个收到
 * "该任务已被他人处理"的提示。
 */
@Data
@TableName("wf_approval_task")
public class WorkflowApprovalTask {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务审核主记录ID */
    private Long businessRecordId;

    /** 审核实例ID */
    private Long approvalInstanceId;

    /** 审核提供方：1本地 2企业微信 3钉钉 */
    private Integer providerType;

    /** 节点编码 */
    private String nodeCode;

    /** 节点名称 */
    private String nodeName;

    /** 节点类型：START、APPROVAL、CC、END */
    private String nodeType;

    /** 节点顺序 */
    private Integer nodeOrder;

    /** 本地审核人ID（处理时回填，待处理时为空表示"待有权限的人处理"） */
    private Long approverUserId;

    /** 审核人姓名 */
    private String approverName;

    /** 任务状态：1待处理 2已通过 3已驳回 4已转交 5已撤回 6已取消 7已跳过 */
    private Integer taskStatus;

    /** 动作结果：PASS、REJECT、TRANSFER、SKIP */
    private String actionResult;

    /** 审核意见 */
    private String commentText;

    /** 任务分配时间（即提交审核的时间） */
    private LocalDateTime assignedAt;

    /** 任务完成时间 */
    private LocalDateTime finishedAt;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;

    /** 乐观锁版本号：带上读到的值更新，影响行数为 0 说明任务已被他人处理 */
    @Version
    private Long version;
}
