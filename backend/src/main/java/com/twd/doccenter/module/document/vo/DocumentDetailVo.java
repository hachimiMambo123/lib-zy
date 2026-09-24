package com.twd.doccenter.module.document.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文档详情（需求 M05-008、M05-009）：摘要区 + 概览页签一次取回。
 *
 * <p>分类、图号、所属部门、负责人、父级文档、直接子级、访问策略、密级、管控级别、当前版本，
 * 以及概览里的编号、名称、来源、版本规则、关键词、描述、时间。版本 / 权限 / 扩展字段 / 标签 /
 * 审计日志各有各的接口，不塞进这个对象里。
 */
@Data
public class DocumentDetailVo {

    /** 文档ID */
    private Long id;

    /** 文档编号 */
    private String docNo;

    /** 文档名称 */
    private String docName;

    /** 图号 */
    private String drawingNo;

    /** 分类ID */
    private Long categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 归属部门ID */
    private Long deptId;

    /** 归属部门名称 */
    private String deptName;

    /** 负责人用户ID */
    private Long ownerUserId;

    /** 负责人姓名 */
    private String ownerName;

    /** 父级文档ID */
    private Long parentDocumentId;

    /** 父级文档名称 */
    private String parentDocName;

    /** 直接子级数量 */
    private Integer childCount;

    /** 访问策略：1公开 2继承分类 3自定义 */
    private Integer accessPolicy;

    /** 密级：1普通 2内部 3受限 4机密 */
    private Integer confidentialityLevel;

    /** 受控级别：1非受控 2受控 */
    private Integer controlLevel;

    /** 文档状态：1草稿 2待审核 3已发布 4已作废 5已归档 */
    private Integer status;

    /** 文档级版本规则ID */
    private Long versionRuleId;

    /** 生效的版本规则名称（文档级为空时取分类绑定的那条，都没有则空） */
    private String versionRuleName;

    /** 来源类型：1内部文件 2外来文件 */
    private Integer sourceType;

    /** 关键词 */
    private String keywords;

    /** 描述 */
    private String description;

    /** 当前版本号 */
    private String latestVersionNo;

    /** 当前版本ID */
    private Long currentVersionId;

    /** 当前版本文件名 */
    private String currentFileName;

    /** 当前版本文件ID（预览 / 下载入口用） */
    private Long currentFileId;

    /** 当前版本文件上传状态：0待上传 1上传中 2上传成功 3上传失败 */
    private Integer currentFileUploadStatus;

    /** 已绑定标签 */
    private List<TagVo> tags;

    /** 生效时间 */
    private LocalDateTime effectiveDate;

    /** 失效时间 */
    private LocalDateTime expiryDate;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
