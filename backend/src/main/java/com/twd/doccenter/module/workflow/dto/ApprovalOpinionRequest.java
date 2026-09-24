package com.twd.doccenter.module.workflow.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 审批任务处理入参（需求 M07-002）：通过 / 驳回时填写的审批意见。
 *
 * <p>"驳回必须填写审批意见"这条规则与动作绑定，因此不在 DTO 上用 {@code @NotBlank} 写死，
 * 而是在 service 里按动作判断——用一个"可选"字段承接两种动作，避免通过时被迫填意见。
 */
@Data
public class ApprovalOpinionRequest {

    /** 审批意见，最长 1000 字符（与 {@code wf_approval_task.comment_text} 列宽一致） */
    @Size(max = 1000, message = "审批意见不能超过 1000 个字符")
    private String comment;
}
