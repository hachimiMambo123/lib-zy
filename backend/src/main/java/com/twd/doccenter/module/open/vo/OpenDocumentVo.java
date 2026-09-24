package com.twd.doccenter.module.open.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 开放接口查询到的文档（需求 M11-002）。
 *
 * <p>只包含**未删除、状态已发布、当前版本原文件上传成功**的文档（需求 M11-004 / M11-004 的结果过滤）。
 * 基础信息之外带当前版本信息、扩展字段与**临时预览/下载链接**（预签名地址，短有效期，
 * 过期后重新查询即可拿到新链接）。
 */
@Data
public class OpenDocumentVo {

    /** 文档ID */
    private Long documentId;

    /** 文档编号 */
    private String docNo;

    /** 文档名称 */
    private String docName;

    /** 图号 */
    private String drawingNo;

    /** 分类编码 */
    private String categoryCode;

    /** 分类名称 */
    private String categoryName;

    /** 归属部门名称 */
    private String deptName;

    /** 负责人姓名 */
    private String ownerName;

    /** 密级：1普通 2内部 3受限 4机密 */
    private Integer confidentialityLevel;

    /** 受控级别：1非受控 2受控 */
    private Integer controlLevel;

    /** 来源类型：1内部文件 2外来文件 */
    private Integer sourceType;

    /** 关键词 */
    private String keywords;

    /** 描述 */
    private String description;

    /** 生效时间 */
    private LocalDateTime effectiveDate;

    /** 失效时间 */
    private LocalDateTime expiryDate;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    /** 当前版本（含文件与临时链接） */
    private OpenDocumentVersionVo currentVersion;

    /** 扩展字段值（该文档已经录过的字段） */
    private List<OpenDocumentExtValueVo> extFields;
}
