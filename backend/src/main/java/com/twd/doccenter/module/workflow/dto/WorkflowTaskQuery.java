package com.twd.doccenter.module.workflow.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/**
 * 审批任务查询条件（需求 M07-001）。
 *
 * <p>三个筛选项与审批任务页一致：
 * <ul>
 *   <li>{@code keyword} —— 一个输入框同时匹配业务单号、业务标题、文档名称
 *       （系统输入框的提示语就是"业务单号/标题/文档名称"）；</li>
 *   <li>{@code taskStatus} —— 任务状态下拉；</li>
 *   <li>{@code businessType} —— 业务类型（业务类型为**文本输入**，不是下拉，取值如
 *       {@code DOC_VERSION_PUBLISH}）。</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WorkflowTaskQuery extends PageQuery {

    /** 业务单号 / 业务标题 / 文档名称，三者任一模糊匹配 */
    private String keyword;

    /** 任务状态：1待处理 2已通过 3已驳回 4已转交 5已撤回 6已取消 7已跳过 */
    private Integer taskStatus;

    /** 业务类型，精确匹配（如 DOC_VERSION_PUBLISH） */
    private String businessType;

    /**
     * 排序列：{@code businessNo} 业务单号、{@code assignedAt} 分配时间、{@code finishedAt} 完成时间。
     * 保持一致只有这三列可排序；给其它值（或为空）时按默认的分配时间倒序，不报错。
     */
    private String sortField;

    /** 排序方向：{@code asc} 升序，其它值（含为空）按降序 */
    private String sortOrder;

    /** 仅供受控业务查询使用：完成时间下限。 */
    private LocalDateTime finishedFrom;
}

