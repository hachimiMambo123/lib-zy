package com.twd.doccenter.module.file.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件对象信息（需求 M09-001：返回原始文件名、大小、类型、摘要）。
 *
 * <p>{@code bucketName} 与 {@code objectKey} 是存储实现细节，只用于排查问题，
 * 不对前端暴露路径拼接规则。
 */
@Data
public class FileObjectVo {

    /** 文件ID，即需求里的"文件编号" */
    private Long id;

    /** 用户上传时的原始文件名 */
    private String originalFileName;

    /** 系统存储文件名，UUID+小写扩展名 */
    private String storedFileName;

    /** 文件后缀名，小写，不带点 */
    private String fileExt;

    /** 文件MIME类型 */
    private String contentType;

    /** 文件大小，单位字节 */
    private Long fileSize;

    /** 文件MD5摘要 */
    private String fileMd5;

    /** 文件SHA256摘要 */
    private String fileSha256;

    /** 上传状态：1成功 0失败 */
    private Integer uploadStatus;

    /** 能否在线预览（按后缀判定，见 FileService） */
    private Boolean previewable;

    /** 上传时间 */
    private LocalDateTime createdAt;
}
