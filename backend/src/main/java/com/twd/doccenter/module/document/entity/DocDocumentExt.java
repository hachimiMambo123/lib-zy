package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档扩展字段值（{@code doc_document_ext}）。
 *
 * <p>唯一索引 {@code (document_id, field_id)}：保存扩展字段用 upsert 语义（先查再更/插入），
 * 并发交给唯一索引兜底。字段值不随分类继承——继承的是字段定义，值要每份文档自己录。
 */
@Data
@TableName("doc_document_ext")
public class DocDocumentExt {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文档ID */
    private Long documentId;

    /** 分类自定义字段ID */
    private Long fieldId;

    /** 字段值（统一按字符串存，布尔与数字在读写时按字段类型转换） */
    private String fieldValue;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
