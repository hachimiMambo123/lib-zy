package com.twd.doccenter.common.constant;

/**
 * 文档变更类型字典：{@code doc_change_log.change_type}（AGENTS.md 第 6 节）。
 *
 * <p>写入方是真正执行动作的模块：模块五写新建/改元数据/上传版本/发布/作废/回滚；
 * 模块七写提交审核与审批结果。
 */
public final class ChangeType {

    /** 新建文档 */
    public static final String CREATE_DOC = "CREATE_DOC";

    /** 更新元数据 */
    public static final String UPDATE_META = "UPDATE_META";

    /** 上传版本 */
    public static final String UPLOAD_VERSION = "UPLOAD_VERSION";

    /** 发布版本 */
    public static final String PUBLISH = "PUBLISH";

    /** 作废 */
    public static final String VOID = "VOID";

    /** 版本回滚 */
    public static final String ROLLBACK = "ROLLBACK";

    /** 提交审核 */
    public static final String SUBMIT_APPROVAL = "SUBMIT_APPROVAL";

    /** 审批通过 */
    public static final String APPROVE = "APPROVE";

    /** 审批驳回 */
    public static final String REJECT = "REJECT";

    /** 归档 */
    public static final String ARCHIVE = "ARCHIVE";

    private ChangeType() {
    }
}
