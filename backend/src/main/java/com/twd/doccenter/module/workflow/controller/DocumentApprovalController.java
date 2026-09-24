package com.twd.doccenter.module.workflow.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.workflow.dto.SubmitApprovalRequest;
import com.twd.doccenter.module.workflow.service.ApprovalQueryService;
import com.twd.doccenter.module.workflow.service.ApprovalService;
import com.twd.doccenter.module.workflow.vo.ApprovalFlowVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 文档侧的审批入口：提交审核与「审批流程」页签。
 *
 * <p>路径挂在 {@code /api/doc/documents/**} 下（这两个功能是文档详情页的一部分），
 * 实现放在审批模块：写的是 {@code wf_} 四张表，回写的也是审批结果带来的文档与版本状态。
 *
 * <p>权限标识取线上文档台账里的按钮：提交审核 {@code doc:document:submitApproval}、
 * 查看审批流程 {@code doc:document:viewHistory}（线上就是这么分的两个标识）。
 */
@RestController
@RequestMapping("/api/doc/documents/{documentId}")
@RequiredArgsConstructor
public class DocumentApprovalController {

    private final ApprovalService approvalService;
    private final ApprovalQueryService approvalQueryService;

    /** 提交审核：把某个草稿 / 已驳回的版本送审 */
    @PostMapping("/versions/{versionId}/submit-approval")
    @RequiresPermission("doc:document:submitApproval")
    public ApiResponse<Long> submit(@PathVariable Long documentId, @PathVariable Long versionId,
                                    @Valid @RequestBody(required = false) SubmitApprovalRequest request,
                                    HttpServletRequest httpRequest) {
        return ApiResponse.success(approvalService.submitApproval(documentId, versionId,
                request == null ? null : request.getApplyReason(), LoginUserContext.require(), httpRequest));
    }

    /** 审批流程页签：版本筛选 + 审批状态 / 流程名称 / 当前节点 + 节点表 */
    @GetMapping("/approval-flow")
    @RequiresPermission("doc:document:viewHistory")
    public ApiResponse<ApprovalFlowVo> flow(@PathVariable Long documentId,
                                            @RequestParam(required = false) Long versionId) {
        return ApiResponse.success(approvalQueryService.flow(documentId, versionId, LoginUserContext.require()));
    }
}
