package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

/**
 * 文档状态分布的一项。
 */
@Data
public class DashboardStatusCountVo {

    /** 文档状态：1草稿 2待审核 3已发布 4已作废 5已归档 */
    private Integer status;

    /** 状态名称 */
    private String label;

    /** 该状态下的文档数 */
    private long count;
}
