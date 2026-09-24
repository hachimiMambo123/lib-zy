package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

/**
 * 近 7 日趋势的一个点（需求 M02-003，折线图的一天）。
 */
@Data
public class TrendPointVo {

    /** 横轴标签，形如 {@code 9/18}（与线上一致） */
    private String date;

    /** 当日上传数（当日新增的文档版本数） */
    private long uploadCount;

    /** 当日访问量（当日文档访问日志条数） */
    private long accessCount;
}
