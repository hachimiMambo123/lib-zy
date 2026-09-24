package com.twd.doccenter.module.workflow.vo;

import lombok.Data;

import java.util.List;

/**
 * 文档详情「审批流程」页签的数据（需求 M05-010 的页签口径 + M07-008 流程记录）。
 *
 * <p>页签结构与线上一致：先按版本筛选，再展示"审批状态 / 流程名称 / 当前节点"三行摘要，
 * 下面是该版本的流转节点表（节点、审批人、结果、审批时间、意见）。
 *
 * <p>三处取值口径：
 * <ul>
 *   <li><b>审批状态</b>取**文档状态**（草稿 / 待审核 / 已发布 / 已作废 / 已归档）——
 *       线上的这个位置显示的正是文档状态（草稿文档显示"草稿"、已发布文档显示"已发布"）；</li>
 *   <li><b>流程名称</b>固定为空：表结构里没有流程模板（{@code wf_approval_task} 上的节点字段
 *       由代码写入），线上这个位置同样是 {@code -}；</li>
 *   <li><b>当前节点</b>只在有进行中审核时给出（本地审核只有一个审批节点），
 *       其余情况为空，与线上的 {@code -} 一致。</li>
 * </ul>
 */
@Data
public class ApprovalFlowVo {

    /** 文档ID */
    private Long documentId;

    /** 文档状态：1草稿 2待审核 3已发布 4已作废 5已归档（页签里的「审批状态」） */
    private Integer documentStatus;

    /** 版本筛选候选项（当前版本在最前，其余按版本序号倒序） */
    private List<ApprovalVersionOptionVo> versions;

    /** 当前展示的版本ID（未指定时取当前版本，没有当前版本则取最新一个版本） */
    private Long versionId;

    /** 流程名称，本期恒为空（没有流程模板表） */
    private String flowName;

    /** 当前节点：有进行中审核时为节点名称，否则为空 */
    private String currentNode;

    /** 该版本的流转节点表（按时间倒序，最近的动作在最前） */
    private List<ApprovalFlowNodeVo> nodes;
}
