package com.twd.doccenter.module.audit.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档访问日志一行（需求 M08-004：适用于受控文件、涉密文件、重点图纸的访问追踪）。
 *
 * <p>列对照线上文档访问日志页（文档、操作、操作人、IP、时间），另外带出文档编号/名称、
 * 版本号与访问结果：线上"文档"列显示的是文档ID，本项目显示"编号 + 名称"，
 * 并保留访问结果与失败原因——失败的访问（无权限、文件不可预览…）同样是要追的问题，
 * 线上这一页没有结果列（差异记在 {@code docs/页面清单.md}）。
 */
@Data
public class DocAccessLogVo {

    /** 日志ID */
    private Long id;

    /** 文档ID */
    private Long documentId;

    /** 文档编号 */
    private String docNo;

    /** 文档名称 */
    private String docName;

    /** 版本ID，为空表示访问的是文档主信息 */
    private Long versionId;

    /** 版本号 */
    private String versionNo;

    /** 访问类型：1查看详情 2在线预览 3下载原件 4下载受控件 5查看历史版本 */
    private Integer accessType;

    /** 操作人用户ID */
    private Long operatorUserId;

    /** 操作人姓名 */
    private String operatorName;

    /** 客户端IP */
    private String ip;

    /** 访问结果：1成功 0失败 */
    private Integer resultStatus;

    /** 失败原因 */
    private String failReason;

    /** 访问时间 */
    private LocalDateTime createdAt;
}
