package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

import java.util.List;

/**
 * 首页工作台的全部数据（需求 M02-001 ~ M02-004）。
 *
 * <p>一次返回四个指标卡片 + 三个图表，页面打开只发一个请求——首页是登录后的落地页，
 * 拆成四个请求会让首屏出现"有的卡片有数、有的还在转"的半成品状态。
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

    /** 各类型文件数量（柱状图） */
    private List<FileTypeCountVo> fileTypeCounts;

    /** 近 7 日趋势（折线图，含上传数与访问量两条） */
    private List<TrendPointVo> trend;

    /** 操作类型分布（环形图） */
    private List<OperationTypeCountVo> operationTypes;
}
