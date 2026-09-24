package com.twd.doccenter.module.document.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.document.entity.DocVersionRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 版本号规则 mapper。规则的增删改查在模块六实现，模块四只读它做分类绑定。
 *
 * <p>删除规则前要数"有多少分类/文档绑定了它"，分类侧的计数在
 * {@link DocCategoryMapper#countVersionRuleBindings}、文档侧在
 * {@link DocDocumentMapper#countByVersionRule}，都是只读关联。
 */
@Mapper
public interface DocVersionRuleMapper extends BaseMapper<DocVersionRule> {
}
