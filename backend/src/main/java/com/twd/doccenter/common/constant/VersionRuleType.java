package com.twd.doccenter.common.constant;

/**
 * 版本号规则类型字典：{@code doc_version_rule.rule_type}（AGENTS.md 第 6 节）。
 *
 * <p>{@link #CUSTOM} 是字典里的"自定义扩展预留"，本期不实现——配了它生成版本号时会被明确拒绝，
 * 而不是悄悄按别的规则生成一个版本号。
 */
public final class VersionRuleType {

    /** 字母递增：A、B、…、Z、AA、AB */
    public static final int ALPHA = 1;

    /** 主版本递增：1.0、2.0、3.0 */
    public static final int MAJOR = 2;

    /** 主次版本递增：1.0、1.1、2.0 */
    public static final int MAJOR_MINOR = 3;

    /** 日期+流水：20260423-001 */
    public static final int DATE_SEQ = 4;

    /** 手工输入（正则校验） */
    public static final int MANUAL = 5;

    /** 自定义扩展预留（本期不实现） */
    public static final int CUSTOM = 6;

    private VersionRuleType() {
    }
}
