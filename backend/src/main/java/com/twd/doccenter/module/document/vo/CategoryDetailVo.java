package com.twd.doccenter.module.document.vo;

import lombok.Data;

/**
 * 分类详情（右侧「分类详情」的基础信息区）。
 *
 * <p>字段与线上一致：分类编码、版本规则、状态、排序；分类名称与 ID 显示在标题上。
 */
@Data
public class CategoryDetailVo {

    /** 分类ID */
    private Long id;

    /** 父分类ID，0表示根分类 */
    private Long parentId;

    /** 上级分类名称，根分类为「根分类」 */
    private String parentName;

    /** 分类名称 */
    private String categoryName;

    /** 分类编码 */
    private String categoryCode;

    /** 默认版本号规则ID */
    private Long versionRuleId;

    /** 默认版本号规则名称，未绑定时为空 */
    private String versionRuleName;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 排序号 */
    private Integer sortNo;
}
