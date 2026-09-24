package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档版本（{@code doc_version}）：文件内容挂在版本上。
 *
 * <p>三条硬约束（AGENTS.md 第 6 节）：
 * <ul>
 *   <li>{@code (document_id, version_no)} 与 {@code (document_id, version_seq)} 都是唯一索引：
 *       新版本序号在文档内递增，并发撞车靠唯一索引兜底重试，不用 {@code max(seq) + 1} 裸奔；</li>
 *   <li>同一文档只能有一条 {@code is_current = 1} 的版本，发布新版本时要在<b>同一事务</b>里
 *       更新 {@code is_current} 与 {@code doc_document.current_version_id}、{@code latest_version_no}；</li>
 *   <li>已发布版本的原文件不得覆盖，新内容只能作为新版本产生。</li>
 * </ul>
 */
@Data
@TableName("doc_version")
public class DocVersion {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属文档ID */
    private Long documentId;

    /** 版本号，如 A、AA、1.0、2.1、20260423-001 */
    private String versionNo;

    /** 版本序号，用于排序，通常递增 */
    private Integer versionSeq;

    /** 版本类型：1初版 2修订版 3回滚生成版 */
    private Integer versionType;

    /** 本次版本变更说明 */
    private String changeSummary;

    /** 主文件对象ID，上传成功后回填 */
    private Long fileId;

    /** 预览文件对象ID，可为空 */
    private Long previewFileId;

    /** 文件上传状态：0待上传 1上传中 2上传成功 3上传失败 */
    private Integer fileUploadStatus;

    /** 文件上传失败原因 */
    private String fileUploadError;

    /** 文件上传成功时间 */
    private LocalDateTime fileUploadedAt;

    /** 版本状态：1草稿 2待审核 3已发布 4已驳回 5已作废 */
    private Integer status;

    /** 是否当前版本：1是 0否 */
    private Integer isCurrent;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 发布人ID */
    private Long publishedBy;

    /** 审批状态：0无需审批 1待审批 2审批通过 3审批驳回 */
    private Integer approvalStatus;

    /** 创建人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
