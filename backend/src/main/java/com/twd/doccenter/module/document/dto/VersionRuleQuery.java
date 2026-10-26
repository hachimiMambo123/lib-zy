package com.twd.doccenter.module.document.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 版本规则列表查询（系统筛选：规则名称、规则编码、规则类型、状态）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class VersionRuleQuery extends PageQuery {

    /** 规则名称，模糊匹配 */
    private String ruleName;

    /** 规则编码，模糊匹配 */
    private String ruleCode;

    /** 规则类型：1字母递增 … 6自定义扩展预留 */
    private Integer ruleType;

    /** 状态：1启用 0停用 */
    private Integer status;
}
