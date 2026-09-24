package com.twd.doccenter.module.document.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 权限规则列表查询（线上「权限规则」页的筛选：目标类型 + 目标）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PermissionRuleQuery extends PageQuery {

    /** 目标类型：1分类 2文档 */
    private Integer targetType;

    /** 目标ID，配合目标类型使用 */
    private Long targetId;
}
