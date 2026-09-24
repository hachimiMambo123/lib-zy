package com.twd.doccenter.common.constant;

/**
 * 审批业务类型字典：{@code wf_business_record.business_type}（AGENTS.md 第 6 节）。
 *
 * <p>本期只做文档版本提交与发布这一类业务（线上审批任务列表里的业务类型实测取值就是
 * {@code DOC_VERSION_PUBLISH}）；文档级发布、作废走各自的直接入口，不经审批。
 * {@code business_id} 存的是**版本ID**（业务对象是版本，业务单号取文档编号）。
 */
public final class WorkflowBusinessType {

    /** 文档版本提交审核（通过后按配置发布） */
    public static final String DOC_VERSION_PUBLISH = "DOC_VERSION_PUBLISH";

    private WorkflowBusinessType() {
    }
}
