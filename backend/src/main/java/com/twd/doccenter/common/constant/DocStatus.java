package com.twd.doccenter.common.constant;

/**
 * 文档状态字典：{@code doc_document.status}（AGENTS.md 第 6 节）。
 *
 * <p>合法流转（服务端逐一校验，不靠前端隐藏按钮）：
 * <pre>
 *   1 草稿 --发布--> 3 已发布 --作废--> 4 已作废 --重新启用--> 3 已发布
 *   3 已发布 --归档--> 5 已归档 --重新启用--> 3 已发布
 *   1 草稿 --作废--> 4 已作废
 * </pre>
 * 「待审核」由模块七的提交审核流程写入；历史资料优先归档或作废，不用删除代替。
 */
public final class DocStatus {

    /** 草稿 */
    public static final int DRAFT = 1;

    /** 待审核 */
    public static final int PENDING_APPROVAL = 2;

    /** 已发布 */
    public static final int PUBLISHED = 3;

    /** 已作废 */
    public static final int VOIDED = 4;

    /** 已归档 */
    public static final int ARCHIVED = 5;

    private DocStatus() {
    }
}
