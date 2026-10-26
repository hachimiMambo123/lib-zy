package com.twd.doccenter.module.dashboard.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 首页「待办审批」列表的一行。
 */
@Data
public class DashboardPendingTaskVo {

    private Long id;

    private String businessNo;

    private String businessTitle;

    private String docName;

    private String versionNo;

    private String starterName;

    private LocalDateTime assignedAt;
}
