package com.twd.doccenter.module.file.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件的预览 / 下载链接（需求 M09-003）。
 *
 * <p>链接是对象存储的预签名 URL，短有效期，过期后需要重新获取；
 * 有效期的分钟数取 {@code app.minio.presign-expire-minutes}。
 * 下载链接由存储侧带 {@code Content-Disposition: attachment} 与原始文件名，
 * 预览链接带 {@code inline}。
 */
@Data
public class FileUrlVo {

    /** 文件ID */
    private Long fileId;

    /** 原始文件名 */
    private String originalFileName;

    /** 文件大小，单位字节 */
    private Long fileSize;

    /** 文件MIME类型 */
    private String contentType;

    /** 能否在线预览 */
    private Boolean previewable;

    /** 预签名访问地址 */
    private String url;

    /** 链接失效时间 */
    private LocalDateTime expiresAt;
}
