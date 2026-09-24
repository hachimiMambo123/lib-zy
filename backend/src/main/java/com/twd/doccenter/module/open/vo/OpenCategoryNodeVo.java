package com.twd.doccenter.module.open.vo;

import lombok.Data;

import java.util.List;

/**
 * 开放分类树的一个节点（需求 M11-001）。
 *
 * <p>只含**启用**分类；每个节点带上该类可搜索的自定义字段定义（**含继承**：本级与全部祖先分类里
 * 启用且「支持搜索」的字段，本级的排在前面）——调用方按分类编码查询文档时，用得到的字段就是这些。
 * 分类编码全局唯一，因此继承不会出现同码冲突。
 */
@Data
public class OpenCategoryNodeVo {

    /** 分类ID */
    private Long id;

    /** 分类编码（组合查询文档时按它过滤） */
    private String categoryCode;

    /** 分类名称 */
    private String categoryName;

    /** 排序号 */
    private Integer sortNo;

    /** 可搜索的自定义字段（本级 + 继承，本级在前） */
    private List<OpenCategoryFieldVo> searchableFields;

    /** 子分类，叶子为空 */
    private List<OpenCategoryNodeVo> children;
}
