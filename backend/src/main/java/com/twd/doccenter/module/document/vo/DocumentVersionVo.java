package com.twd.doccenter.module.document.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档版本（「版本」页签一行：版本号、类型、状态、文件、变更说明、发布时间及可执行动作）。
 *
 * <p>预览与下载直接拿 {@code fileId} 调文件服务（模块九的 `/api/files/{id}/preview-url`
 * 与 `/download-url`），这里只带出文件名与大小用于展示。
 */
@Data
public class DocumentVersionVo {

    /** 版本ID */
    private Long id;

    /** 版本号 */
    private String versionNo;

    /** 版本序号 */
    private Integer versionSeq;

    /** 版本类型：1初版 2修订版 3回滚生成版 */
    private Integer versionType;

    /** 版本状态：1草稿 2待审核 3已发布 4已驳回 5已作废 */
    private Integer status;

    /** 变更说明 */
    private String changeSummary;

    /** 是否当前版本：1是 0否 */
    private Integer isCurrent;

    /** 原文件ID */
    private Long fileId;

    /** 原文件名 */
    private String fileName;

    /** 原文件大小 */
    private Long fileSize;

    /** 文件上传状态：0待上传 1上传中 2上传成功 3上传失败 */
    private Integer fileUploadStatus;

    /** 文件上传失败原因 */
    private String fileUploadError;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 创建人姓名 */
    private String createdByName;
}
