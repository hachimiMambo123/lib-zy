package com.twd.doccenter.module.audit.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档变更日志一行（需求 M08-005、M08-006：展示变更摘要及变更前/变更后信息）。
 *
 * <p>列对照线上文档变更日志页：日志ID、文档ID、版本ID、变更类型、变更摘要、操作人、
 * 变更前、变更后、变更时间。本项目把文档ID/版本ID 换成"文档编号 + 名称"与版本号
 * （需求 M08-006 的原文就是按文档编号、版本编号查询），变更前/变更后照线上原样下发 JSON 文本，
 * 由前端放在两列里、悬停看全文。
 */
@Data
public class DocChangeLogVo {

    /** 日志ID */
    private Long id;

    /** 文档ID */
    private Long documentId;

    /** 文档编号 */
    private String docNo;

    /** 文档名称 */
    private String docName;

    /** 版本ID，可为空 */
    private Long versionId;

    /** 版本号 */
    private String versionNo;

    /** 变更类型码值，如 CREATE_DOC、UPLOAD_VERSION、PUBLISH */
    private String changeType;

    /** 变更说明 */
    private String changeSummary;

    /** 变更前快照 JSON */
    private String beforeJson;

    /** 变更后快照 JSON */
    private String afterJson;

    /** 操作人用户ID */
    private Long operatorUserId;

    /** 操作人姓名 */
    private String operatorName;

    /** 变更时间 */
    private LocalDateTime createdAt;
}
