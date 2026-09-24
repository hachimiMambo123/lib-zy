package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.document.entity.DocDocumentTag;
import com.twd.doccenter.module.document.vo.TagVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文档与标签关联 mapper。
 *
 * <p>给文档保存标签是整表覆盖（先按文档删、再插入新的），避免出现"界面上取消了其实还关联着"的脏数据；
 * 唯一索引 {@code (document_id, tag_id)} 兜底重复插入。
 */
@Mapper
public interface DocDocumentTagMapper extends BaseMapper<DocDocumentTag> {

    /** 某文档已绑定的标签 */
    List<TagVo> selectTagsByDocument(@Param("documentId") Long documentId);
}
