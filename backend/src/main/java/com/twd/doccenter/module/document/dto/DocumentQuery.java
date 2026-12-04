package com.twd.doccenter.module.document.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 文档台账查询条件（需求 M05-001：按编号、名称、图号、负责人、部门、状态与扩展字段组合筛选）。
 *
 * <p>分类筛选来自左侧分类目录（选中分类时按该分类过滤，含下级由调用方决定是否传多个 ID）。
 * 扩展字段筛选是一组「字段编码 + 值」的条件，多条件之间是"与"的关系。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DocumentQuery extends PageQuery {

    /** 分类ID集合（左侧分类目录选中项，含下级） */
    private List<Long> categoryIds;

    /** 编号，模糊匹配 */
    private String docNo;

    /** 名称，模糊匹配 */
    private String docName;

    /** 图号，模糊匹配 */
    private String drawingNo;

    /** 负责人用户ID */
    private Long ownerUserId;

    /** 归属部门ID（前端传入的筛选项，单个部门） */
    private Long deptId;

    /**
     * 归属部门ID集合：由服务端根据 {@link #deptId} 展开成"该部门 + 全部下级"，不接受前端直接传入。
     * 非空时按此集合过滤，优先于 {@link #deptId}。
     */
    private List<Long> deptIds;

    /** 文档状态：1草稿 2待审核 3已发布 4已作废 5已归档 */
    private Integer status;

    /** 扩展字段筛选：字段编码与值（值按模糊匹配） */
    private List<ExtFilter> extFilters;

    /** 单个扩展字段筛选条件 */
    @Data
    public static class ExtFilter {

        /** 字段编码（{@code doc_category_field.field_code}） */
        private String fieldCode;

        /** 期望的字段值，模糊匹配 */
        private String value;
    }
}
