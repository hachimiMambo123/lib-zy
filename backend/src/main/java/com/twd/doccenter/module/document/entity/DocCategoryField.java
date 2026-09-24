package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分类自定义字段定义（{@code doc_category_field}）。
 *
 * <p>两条硬约束（AGENTS.md 第 6 节 + 表结构）：
 * <ul>
 *   <li>{@code field_code} <b>全局唯一</b>且创建后不可修改——它同时是文档扩展字段值
 *       （{@code doc_document_ext}）对外可识别的键；</li>
 *   <li>字段定义可被后代分类<b>继承</b>（父分类的启用字段在全部后代分类生效），
 *       但字段值不继承。</li>
 * </ul>
 * 停用字段不再出现在后代分类里，也不再要求文档录入；但本级分类的字段列表里仍要显示停用的那几条，
 * 否则停用之后就再也没有地方把它启用回来。
 */
@Data
@TableName("doc_category_field")
public class DocCategoryField {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 字段定义分类ID，也是继承起点 */
    private Long categoryId;

    /** 字段编码，全局唯一，创建后不可修改 */
    private String fieldCode;

    /** 字段名称 */
    private String fieldName;

    /** 字段类型：1文本 2数字 3日期 4下拉 5布尔 */
    private Integer fieldType;

    /** 是否必填：1是 0否 */
    private Integer isRequired;

    /** 是否支持搜索：1是 0否 */
    private Integer isSearchable;

    /** 同一来源分类内排序号，越小越靠前 */
    private Integer sortNo;

    /** 下拉选项JSON，field_type=4时使用 */
    private String optionsJson;

    /** 字段状态：1启用 0停用 */
    private Integer status;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
