package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.document.entity.DocDocumentExt;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文档扩展字段值 mapper。
 *
 * <p>值的读写都按文档维度走（{@code selectList(document_id = ?)}），保存用 upsert 语义，
 * 唯一索引 {@code (document_id, field_id)} 兜底并发。
 */
@Mapper
public interface DocDocumentExtMapper extends BaseMapper<DocDocumentExt> {
}
