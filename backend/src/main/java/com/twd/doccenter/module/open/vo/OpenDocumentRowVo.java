package com.twd.doccenter.module.open.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 开放接口文档查询的**扁平**映射结果（只在模块内部使用）。
 *
 * <p>为什么不直接映射成 {@link OpenDocumentVo}：那张 VO 里"当前版本"是一层嵌套，
 * 而本项目的查询统一用扁平 {@code resultType} + service 组装（全仓库没有用过 {@code resultMap}），
 * 因此 SQL 先出这一张扁平结果，再由 service 组装成对外的嵌套结构。
 */
@Data
public class OpenDocumentRowVo {

    private Long documentId;

    private String docNo;

    private String docName;

    private String drawingNo;

    private String categoryCode;

    private String categoryName;

    private String deptName;

    private String ownerName;

    private Integer confidentialityLevel;

    private Integer controlLevel;

    private Integer sourceType;

    private String keywords;

    private String description;

    private LocalDateTime effectiveDate;

    private LocalDateTime expiryDate;

    private LocalDateTime updatedAt;

    /** 当前版本ID */
    private Long versionId;

    /** 当前版本号 */
    private String versionNo;

    /** 版本类型：1初版 2修订版 3回滚生成版 */
    private Integer versionType;

    /** 变更说明 */
    private String changeSummary;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 原文件名 */
    private String fileName;

    /** 原文件后缀名（小写） */
    private String fileExt;

    /** 原文件大小（字节） */
    private Long fileSize;

    /** 原文件在对象存储里的键（service 用它生成预签名链接） */
    private String objectKey;

    /** 原文件的内容类型（预签名时带上下载响应的 Content-Type） */
    private String contentType;

    /** 预览件的对象键（版本上挂了预览件时才有） */
    private String previewObjectKey;

    /** 预览件的文件名 */
    private String previewFileName;

    /** 预览件的内容类型 */
    private String previewContentType;

    /** 预览件后缀名 */
    private String previewFileExt;
}
