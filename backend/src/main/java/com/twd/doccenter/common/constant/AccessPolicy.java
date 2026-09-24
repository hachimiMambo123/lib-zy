package com.twd.doccenter.common.constant;

/**
 * 文档访问策略字典：{@code doc_document.access_policy}（AGENTS.md 第 6 节）。
 *
 * <p>判定顺序：公开直接放行；继承分类看分类级规则；自定义只看本文档自己的规则
 * （文档级规则与分类级规则同时存在时以文档级优先）。
 */
public final class AccessPolicy {

    /** 公开 */
    public static final int PUBLIC = 1;

    /** 继承分类 */
    public static final int INHERIT_CATEGORY = 2;

    /** 自定义 */
    public static final int CUSTOM = 3;

    private AccessPolicy() {
    }
}
