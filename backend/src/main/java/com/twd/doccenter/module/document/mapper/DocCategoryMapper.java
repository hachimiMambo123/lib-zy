package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.document.entity.DocCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 分类 mapper。
 *
 * <p>删除分类前要确认"没有文档挂在这个分类下"，文档表归模块五，这里只做只读计数
 * （写在 XML 里，与文件服务读 {@code doc_version} 同一口径）。
 */
@Mapper
public interface DocCategoryMapper extends BaseMapper<DocCategory> {

    /** 该分类下的文档数量（用于删除前的前置校验） */
    long countDocuments(@Param("categoryId") Long categoryId);

    /** 有多少分类绑定了这条版本规则（删除版本规则前的前置校验） */
    long countVersionRuleBindings(@Param("ruleId") Long ruleId);
}
