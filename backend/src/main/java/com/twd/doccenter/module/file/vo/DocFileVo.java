package com.twd.doccenter.module.file.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件 + 所属文档版本（需求 M09-002：根据文档或版本查询文件详情）。
 *
 * <p>同一版本最多两条：{@code fileRole = MAIN} 是原始文件（{@code doc_version.file_id}），
 * {@code PREVIEW} 是预览件（{@code doc_version.preview_file_id}，可为空）。
 * 文档侧字段（编号、名称、受控级别）一并带出，供调用方直接判断下载留痕口径，
 * 不必再查一次文档。
 */
@Data
public class DocFileVo {

    /** 文件ID */
    private Long fileId;

    /** 文件在版本中的角色：MAIN 原始文件，PREVIEW 预览件 */
    private String fileRole;

    /** 原始文件名 */
    private String originalFileName;

    /** 系统存储文件名 */
    private String storedFileName;

    /** 文件后缀名，小写 */
    private String fileExt;

    /** 文件MIME类型 */
    private String contentType;

    /** 文件大小，单位字节 */
    private Long fileSize;

    /** 文件MD5摘要 */
    private String fileMd5;

    /** 文件SHA256摘要 */
    private String fileSha256;

    /** 文件对象上传状态：1成功 0失败 */
    private Integer uploadStatus;

    /** 文件对象上传时间 */
    private LocalDateTime fileCreatedAt;

    /** 能否在线预览 */
    private Boolean previewable;

    /** 文档ID */
    private Long documentId;

    /** 文档编号 */
    private String docNo;

    /** 文档名称 */
    private String docName;

    /** 受控级别：1非受控 2受控 */
    private Integer controlLevel;

    /** 版本ID */
    private Long versionId;

    /** 版本号 */
    private String versionNo;

    /** 版本序号，用于排序 */
    private Integer versionSeq;

    /** 版本类型：1初版 2修订版 3回滚生成版 */
    private Integer versionType;

    /** 版本状态：1草稿 2待审核 3已发布 4已驳回 5已作废 */
    private Integer versionStatus;

    /** 是否当前版本 */
    private Boolean currentVersion;

    /** 版本文件上传状态：0待上传 1上传中 2上传成功 3上传失败 */
    private Integer fileUploadStatus;

    /** 版本文件上传失败原因 */
    private String fileUploadError;
}
