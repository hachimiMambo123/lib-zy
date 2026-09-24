package com.twd.doccenter.common.constant;

/**
 * 分类扩展字段类型字典：{@code doc_category_field.field_type}（AGENTS.md 第 6 节）。
 *
 * <p>取值与前端下拉、文档详情里的录入控件一一对应，不要在业务代码里裸写数字。
 */
public final class FieldType {

    /** 文本 */
    public static final int TEXT = 1;

    /** 数字 */
    public static final int NUMBER = 2;

    /** 日期 */
    public static final int DATE = 3;

    /** 下拉（选项存 {@code options_json}） */
    public static final int SELECT = 4;

    /** 布尔 */
    public static final int BOOLEAN = 5;

    private FieldType() {
    }
}
