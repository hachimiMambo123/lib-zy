package com.twd.doccenter.common.constant;

/**
 * 密级字典：{@code doc_document.confidentiality_level}（AGENTS.md 第 6 节）。
 */
public final class ConfidentialityLevel {

    /** 普通 */
    public static final int NORMAL = 1;

    /** 内部 */
    public static final int INTERNAL = 2;

    /** 受限 */
    public static final int RESTRICTED = 3;

    /** 机密 */
    public static final int CONFIDENTIAL = 4;

    private ConfidentialityLevel() {
    }
}
