package com.twd.doccenter.module.open.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

/**
 * 开放接口返回的扩展字段值（需求 M11-002 的"扩展字段"）。
 */
@Data
public class OpenDocumentExtValueVo {

    /** 所属文档ID：一次查一页文档的字段值时用来分组，不下发给调用方（父结构里已经有文档ID） */
    @JsonIgnore
    private Long documentId;

    /** 字段编码 */
    private String fieldCode;

    /** 字段名称 */
    private String fieldName;

    /** 字段类型：1文本 2数字 3日期 4下拉 5布尔 */
    private Integer fieldType;

    /** 字段值 */
    private String value;
}
