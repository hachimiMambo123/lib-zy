package com.twd.doccenter.module.workflow.vo;

import lombok.Data;

/**
 * 「审批流程」页签的版本筛选项（线上页签左上角下拉里的一个版本）。
 */
@Data
public class ApprovalVersionOptionVo {

    /** 版本ID */
    private Long versionId;

    /** 版本号 */
    private String versionNo;

    /** 是否当前版本：1是 0否 */
    private Integer isCurrent;
}
