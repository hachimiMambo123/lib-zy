package com.twd.doccenter.module.document.vo;

import lombok.Data;

import java.util.List;

/**
 * 文档的扩展字段与值（「扩展字段」页签一行 = 一个生效字段 + 本文档录的值）。
 *
 * <p>生效字段由分类决定（本级 + 继承，见模块四），{@code value} 是本文档自己录的：
 * 字段定义可继承，字段值不继承（需求 M04-009）。
 */
@Data
public class DocumentExtValueVo {

    /** 文档ID（列表页的扩展字段汇总会带上它，扩展字段页签里不需要） */
    private Long documentId;

    /** 字段定义ID */
    private Long fieldId;

    /** 字段编码 */
    private String fieldCode;

    /** 字段名称 */
    private String fieldName;

    /** 字段类型：1文本 2数字 3日期 4下拉 5布尔 */
    private Integer fieldType;

    /** 是否必填：1是 0否 */
    private Integer isRequired;

    /** 是否可搜索：1是 0否 */
    private Integer isSearchable;

    /** 下拉选项（字段类型为下拉时） */
    private List<String> options;

    /** 字段定义来源分类ID */
    private Long ownerCategoryId;

    /** 字段定义来源分类名称 */
    private String ownerCategoryName;

    /** 是否继承字段（只读展示用） */
    private Boolean inherited;

    /** 字段值，未录入时为空 */
    private String value;
}
