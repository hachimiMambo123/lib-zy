package com.twd.doccenter.common.constant;

/**
 * 是否字典：{@code doc_category_field.is_required}、{@code doc_permission_rule.can_*} 等
 * 「是 / 否」语义的开关列（AGENTS.md 第 6 节）。
 *
 * <p>取值与 {@link EnableStatus} 相同但语义不同（这里说的是"这个能力有没有"，不是"这个对象启用没有"），
 * 单独放一处，避免把两种含义混用。
 */
public final class YesNo {

    /** 是 */
    public static final int YES = 1;

    /** 否 */
    public static final int NO = 0;

    private YesNo() {
    }
}
