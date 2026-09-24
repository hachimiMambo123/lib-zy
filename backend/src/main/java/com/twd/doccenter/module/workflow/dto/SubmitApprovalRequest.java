package com.twd.doccenter.module.workflow.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交审核入参（需求 M07-001 的发起入口，按钮在文档详情的版本行上）。
 *
 * <p>申请说明可选，最长 1000 字符（与 {@code wf_business_record.apply_reason} 列宽一致）；
 * 线上审批任务详情弹窗里有「申请说明」一行，没填时显示 {@code -}。
 */
@Data
public class SubmitApprovalRequest {

    /** 申请说明 */
    @Size(max = 1000, message = "申请说明不能超过 1000 个字符")
    private String applyReason;
}
