package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.document.entity.DocTag;
import com.twd.doccenter.module.document.vo.TagVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 标签 mapper：标签管理页要显示"每个标签被多少文档使用"，用于删除前提示。
 */
@Mapper
public interface DocTagMapper extends BaseMapper<DocTag> {

    /** 标签列表（带使用它的文档数量），按标签名排序 */
    List<TagVo> selectTagsWithCount();

    /** 使用该标签的文档数量 */
    long countDocuments(@Param("tagId") Long tagId);
}
