package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 首页「最近更新」列表的一行。
 */
@Data
public class DashboardRecentDocumentVo {

    private Long id;

    private String docNo;

    private String docName;

    private Integer status;

    private String categoryName;

    private String ownerName;

    private String latestVersionNo;

    private LocalDateTime updatedAt;
}
