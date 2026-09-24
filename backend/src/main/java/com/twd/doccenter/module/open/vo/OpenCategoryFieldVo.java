package com.twd.doccenter.module.open.vo;

import lombok.Data;

import java.util.List;

/**
 * 开放分类树里的可搜索自定义字段定义（需求 M11-001）。
 *
 * <p>只给调用方**查询要用到的**信息：编码（组合查询里传它）、名称、类型与下拉选项。
 * 必填、继承来源这些是维护侧的概念，开放接口不暴露。
 */
@Data
public class OpenCategoryFieldVo {

    /** 字段编码，组合查询文档时的 filter 键 */
    private String fieldCode;

    /** 字段名称 */
    private String fieldName;

    /** 字段类型：1文本 2数字 3日期 4下拉 5布尔 */
    private Integer fieldType;

    /** 下拉类型的可选项（其他类型为空） */
    private List<String> options;
}
