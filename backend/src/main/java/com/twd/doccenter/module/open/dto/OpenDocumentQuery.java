package com.twd.doccenter.module.open.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 开放接口的组合查询条件（需求 M11-002）。
 *
 * <p>四个条件之间是"与"：分类编码（精确，取自开放分类树）、文档编号（模糊）、文档名称（模糊）、
 * 自定义字段组合（一组「字段编码 + 值」，值按模糊匹配，多组之间也是"与"）。
 *
 * <p><b>每页默认 100 条</b>（继承来的 {@link PageQuery} 默认是 10，这里按开放接口的约定改成 100），
 * 硬上限沿用 200：超过上限或页码小于 1 由参数校验直接 400 拒绝，界面友好但会让调用方以为"取到了全部"
 * 的静默截断不做。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OpenDocumentQuery extends PageQuery {

    /** 每页默认条数（开放接口的调用方多半是外部系统，一次多给一些） */
    public static final long DEFAULT_PAGE_SIZE = 100L;

    /** 分类编码，精确匹配（分类树里读到的 categoryCode） */
    private String categoryCode;

    /** 文档编号，模糊匹配 */
    private String docNo;

    /** 文档名称，模糊匹配 */
    private String docName;

    /** 自定义字段组合条件，多组之间是"与" */
    private List<ExtFilter> extFilters;

    public OpenDocumentQuery() {
        setPageSize(DEFAULT_PAGE_SIZE);
    }

    /** 单个自定义字段条件：字段编码 + 期望值（模糊匹配） */
    @Data
    public static class ExtFilter {

        /** 字段编码（分类树 searchableFields 里的 fieldCode） */
        private String fieldCode;

        /** 期望的字段值，模糊匹配；必须给出，空值会明确拒绝 */
        private String value;
    }
}
