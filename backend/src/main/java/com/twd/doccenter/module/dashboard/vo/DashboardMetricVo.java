package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

/**
 * 首页工作台的一个指标卡片（需求 M02-001）。
 *
 * <p>三块内容与线上卡片一致：数值、辅助说明（副标题）、环比变化。
 */
@Data
public class DashboardMetricVo {

    /** 卡片数值 */
    private long value;

    /** 辅助说明（副标题），如「成功 2 / 失败 0」「本年新增 28」 */
    private String subtitle;

    /**
     * 环比百分比：正数增长、负数下降、0 持平。
     *
     * <p>口径见 {@code docs/接口说明.md}：与上一期比较的百分比；上一期为 0 而本期有值时记 +100%
     * （线上"从零起步"显示的就是 +100%），两期都为 0 记 0%。
     */
    private int changePercent;
}
