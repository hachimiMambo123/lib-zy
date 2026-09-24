package com.twd.doccenter.module.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 业务审核主记录（{@code wf_business_record}）：一次业务的"审核单据"。
 *
 * <p><b>同一业务对象同时只允许一个进行中审核</b>，这条约束由数据库保证：生成列
 * {@code active_business_id} 只在 {@code status in (1, 2)} 时等于 {@code business_id}，
 * 配合唯一索引 {@code uk_wf_business_record_active} 生效。因此发起审批不能只"先查后写"，
 * 必须捕获唯一索引冲突（AGENTS.md 第 6 节）。生成列由数据库维护，实体里不映射、不写。
 *
 * <p>{@code current_instance_id} 是当前进行中的实例，{@code latest_instance_id} 是最近一次实例
 * （被驳回后重新提交会新建实例，这里跟着更新）；{@code version} 是乐观锁字段。
 *
 * <p>外部审批平台相关的列（{@code provider_config_id}、{@code recalled_at}、{@code closed_at}）
 * 本期为 NULL：只做本地审核（{@code provider_type = 1}）。
 */
@Data
@TableName("wf_business_record")
public class WorkflowBusinessRecord {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务类型，本期只有 DOC_VERSION_PUBLISH */
    private String businessType;

    /** 业务对象ID：文档版本ID */
    private Long businessId;

    /** 业务单号：取文档编号，用于列表展示与检索 */
    private String businessNo;

    /** 业务标题：文档名称 + 版本号（与线上审批任务列表的显示口径一致） */
    private String businessTitle;

    /** 发起时是否启用审核：0否 1是 */
    private Integer approvalEnabled;

    /** 审核模式：1本地审核 2外部审批平台 3免审直发 */
    private Integer approvalMode;

    /** 审核提供方：1本地 2企业微信 3钉钉 */
    private Integer providerType;

    /** 平台配置ID，外部审批时使用（本期为 NULL） */
    private Long providerConfigId;

    /** 业务审核状态：1待发起 2审核中 3已通过 4已驳回 5已撤回 6已关闭 7异常 */
    private Integer status;

    /** 当前审核实例ID */
    private Long currentInstanceId;

    /** 最近一次审核实例ID */
    private Long latestInstanceId;

    /** 发起原因或申请说明 */
    private String applyReason;

    /** 业务表单快照JSON字符串（版本与文档的关键信息，便于事后追溯当时提交的内容） */
    private String formDataText;

    /** 发起时全局审核配置快照JSON字符串 */
    private String configSnapshotText;

    /** 审核结果摘要 */
    private String resultSummary;

    /** 审核通过时间 */
    private LocalDateTime approvedAt;

    /** 审核驳回时间 */
    private LocalDateTime rejectedAt;

    /** 撤回时间（本期不产生） */
    private LocalDateTime recalledAt;

    /** 关闭时间（本期不产生） */
    private LocalDateTime closedAt;

    /** 发起人ID */
    private Long createdBy;

    /** 发起人姓名 */
    private String createdName;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新人姓名 */
    private String updatedName;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;

    /** 乐观锁版本号：带上读到的值更新，影响行数为 0 说明单据被并发改过 */
    @Version
    private Long version;
}
