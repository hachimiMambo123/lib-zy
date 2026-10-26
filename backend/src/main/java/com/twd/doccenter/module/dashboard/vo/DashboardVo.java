package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

import java.util.List;

/**
 * 首页工作台的全部数据。
 */
@Data
public class DashboardVo {

    /** 今日操作流水 */
    private DashboardMetricVo operationFlow;

    /** 文档总数 */
    private DashboardMetricVo documentTotal;

    /** 当日上传文档 */
    private DashboardMetricVo dailyUpload;

    /** 当日审批数量 */
    private DashboardMetricVo dailyApproval;

    /** 各类型文件数量 */
    private List<FileTypeCountVo> fileTypeCounts;

    /** 近 7 日趋势 */
    private List<TrendPointVo> trend;

    /** 操作类型分布 */
    private List<OperationTypeCountVo> operationTypes;

    /** 文档状态分布 */
    private List<DashboardStatusCountVo> statusCounts;

    /** 当前用户待处理的审批任务 */
    private List<DashboardPendingTaskVo> pendingTasks;

    /** 待处理任务总数 */
    private long pendingTaskTotal;

    /** 最近更新的文档 */
    private List<DashboardRecentDocumentVo> recentDocuments;

    /** 最近文档动态 */
    private List<DashboardChangeVo> recentChanges;
}
