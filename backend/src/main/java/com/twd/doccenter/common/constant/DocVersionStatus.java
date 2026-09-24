package com.twd.doccenter.common.constant;

/**
 * 版本状态字典：{@code doc_version.status}（AGENTS.md 第 6 节）。
 *
 * <p>上传初始版本后是草稿；发布（本地审批通过或免审直发）后是已发布；
 * 被驳回置「已驳回」由模块七写入；作废版本在本模块处理。
 */
public final class DocVersionStatus {

    /** 草稿 */
    public static final int DRAFT = 1;

    /** 待审核 */
    public static final int PENDING_APPROVAL = 2;

    /** 已发布 */
    public static final int PUBLISHED = 3;

    /** 已驳回 */
    public static final int REJECTED = 4;

    /** 已作废 */
    public static final int VOIDED = 5;

    private DocVersionStatus() {
    }
}
