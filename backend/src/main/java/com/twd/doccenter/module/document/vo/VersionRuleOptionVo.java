package com.twd.doccenter.module.document.vo;

import lombok.Data;

/**
 * 版本规则候选项（分类新增/编辑弹窗里的「版本规则」下拉用）。
 *
 * <p>版本规则本身的维护页面属于模块六；模块四只读这个下拉，把分类与规则绑定起来。
 */
@Data
public class VersionRuleOptionVo {

    /** 规则ID */
    private Long id;

    /** 规则名称 */
    private String ruleName;

    /** 规则编码 */
    private String ruleCode;

    /** 规则类型：1字母递增 2主版本递增 3主次版本递增 4日期+流水 5手工输入正则校验 6自定义扩展预留 */
    private Integer ruleType;
}
