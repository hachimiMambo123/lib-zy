package com.twd.doccenter.module.open.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 开放接口返回的当前版本信息（需求 M11-002 的"当前版本信息 + 临时预览/下载链接"）。
 *
 * <p>两个链接都是 MinIO 预签名地址、短有效期（与文件服务同一套预签名实现）：
 * <ul>
 *   <li>{@code downloadUrl}：原文件的下载链接，一定给（文档能出现在结果里就说明原文件上传成功）；</li>
 *   <li>{@code previewUrl}：只在浏览器能直接渲染的格式（PDF / 图片 / 纯文本）上给，其余为 {@code null}，
 *       调用方据 {@code previewable} 判断——不做服务端格式转换（见 {@code docs/待办清单.md}）。</li>
 * </ul>
 */
@Data
public class OpenDocumentVersionVo {

    /** 版本ID */
    private Long versionId;

    /** 版本号 */
    private String versionNo;

    /** 版本类型：1初版 2修订版 3回滚生成版 */
    private Integer versionType;

    /** 变更说明 */
    private String changeSummary;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 原文件名 */
    private String fileName;

    /** 文件后缀名（小写） */
    private String fileExt;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 是否可在线预览（按格式判断，PDF / 图片 / 纯文本为真） */
    private Boolean previewable;

    /** 在线预览链接（预签名），不可预览时为空 */
    private String previewUrl;

    /** 下载链接（预签名） */
    private String downloadUrl;

    /** 链接过期时间（两个链接同一有效期） */
    private LocalDateTime urlExpiresAt;
}
