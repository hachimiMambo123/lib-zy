package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 首页「最近动态」列表的一行。
 */
@Data
public class DashboardChangeVo {

    private Long id;

    private Long documentId;

    private String docName;

    private String changeType;

    private String changeSummary;

    private String operatorName;

    private LocalDateTime createdAt;
}
