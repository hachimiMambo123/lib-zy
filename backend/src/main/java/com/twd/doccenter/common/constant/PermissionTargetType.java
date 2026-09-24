package com.twd.doccenter.common.constant;

/**
 * 权限规则目标类型字典：{@code doc_permission_rule.target_type}（AGENTS.md 第 6 节）。
 *
 * <p>{@link #DOCUMENT}（文档级规则）由模块五、六落地，模块四只写分类级规则。
 */
public final class PermissionTargetType {

    /** 分类 */
    public static final int CATEGORY = 1;

    /** 文档 */
    public static final int DOCUMENT = 2;

    private PermissionTargetType() {
    }
}
