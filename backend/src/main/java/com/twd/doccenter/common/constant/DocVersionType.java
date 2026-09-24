package com.twd.doccenter.common.constant;

/**
 * 版本类型字典：{@code doc_version.version_type}（AGENTS.md 第 6 节）。
 */
public final class DocVersionType {

    /** 初版 */
    public static final int INITIAL = 1;

    /** 修订版 */
    public static final int REVISION = 2;

    /** 回滚生成版 */
    public static final int ROLLBACK = 3;

    private DocVersionType() {
    }
}
