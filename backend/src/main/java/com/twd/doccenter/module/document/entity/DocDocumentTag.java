package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档与标签的关联（{@code doc_document_tag}）。
 *
 * <p>唯一索引 {@code (document_id, tag_id)}：同一文档重复绑同一个标签由数据库兜底；
 * 给文档保存标签时整表覆盖（先删后插），避免出现"看着取消了其实还在"的脏关联。
 */
@Data
@TableName("doc_document_tag")
public class DocDocumentTag {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文档ID */
    private Long documentId;

    /** 标签ID */
    private Long tagId;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;
}
