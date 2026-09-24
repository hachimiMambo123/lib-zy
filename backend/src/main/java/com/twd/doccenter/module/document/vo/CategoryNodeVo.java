package com.twd.doccenter.module.document.vo;

import lombok.Data;

import java.util.List;

/**
 * 分类树节点（左侧「分类树」用）。
 *
 * <p>树节点只带导航需要的字段：名称、编码与启停；版本规则、扩展字段、当前权限都在右侧详情里给。
 */
@Data
public class CategoryNodeVo {

    /** 分类ID */
    private Long id;

    /** 父分类ID，0表示根分类 */
    private Long parentId;

    /** 分类名称 */
    private String categoryName;

    /** 分类编码 */
    private String categoryCode;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 子节点，叶子为空 */
    private List<CategoryNodeVo> children;
}
