package com.twd.doccenter.module.document.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.util.List;

/**
 * 分类扩展字段（「扩展字段」表格的一行）。
 *
 * <p>同一张表同时展示本级字段与继承字段（与线上一致）：{@code inherited = false} 的是本级字段
 * （可维护），{@code true} 的是从祖先分类继承来的（只读），并带出它的来源分类名。
 */
@Data
public class CategoryFieldVo {

    /** 字段定义ID */
    private Long id;

    /** 字段定义所属分类ID（继承字段是祖先分类的ID） */
    private Long ownerCategoryId;

    /** 字段定义所属分类名称，本级字段即当前分类 */
    private String ownerCategoryName;

    /** 是否继承而来：true 只读，false 本级可维护 */
    private Boolean inherited;

    /** 字段编码，全局唯一 */
    private String fieldCode;

    /** 字段名称 */
    private String fieldName;

    /** 字段类型：1文本 2数字 3日期 4下拉 5布尔 */
    private Integer fieldType;

    /** 是否必填：1是 0否 */
    private Integer isRequired;

    /** 是否支持搜索：1是 0否 */
    private Integer isSearchable;

    /** 排序号 */
    private Integer sortNo;

    /**
     * 下拉选项的原始 JSON（数据库列 {@code options_json}），只用于 mapper 取数到 service 的传递，
     * 不对外输出——接口给的是下面的 {@link #options} 列表。
     */
    @JsonIgnore
    private String optionsJson;

    /** 下拉选项（field_type=4 时的选项列表） */
    private List<String> options;

    /** 字段状态：1启用 0停用 */
    private Integer status;
}
