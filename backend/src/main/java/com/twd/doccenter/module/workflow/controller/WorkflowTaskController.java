package com.twd.doccenter.module.workflow.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.module.workflow.dto.ApprovalOpinionRequest;
import com.twd.doccenter.module.workflow.dto.WorkflowTaskQuery;
import com.twd.doccenter.module.workflow.service.ApprovalQueryService;
import com.twd.doccenter.module.workflow.ai.AiReviewService;
import com.twd.doccenter.module.workflow.ai.vo.AiReviewResult;
import com.twd.doccenter.module.workflow.service.ApprovalService;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskDetailVo;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskVo;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 审批任务接口（需求 M07-001 ~ M07-004）。
 *
 * <p>权限标识与「审批流程」菜单一致：查看任务 {@code workflow:task:view}、
 * 审批通过 {@code workflow:instance:approve}、审批驳回 {@code workflow:instance:reject}。
 *
 * <p>除了权限标识这一层，每个任务在 service 里还会按"与我相关 + 部门数据范围 +
 * 文档访问策略 + 审核动作规则"再判一次；看不见的任务按不存在处理。
 * 任务刷新（M07-003）就是重新调用列表接口，因此没有单独的刷新接口。
 */
@RestController
@RequestMapping("/api/workflow/tasks")
@RequiredArgsConstructor
public class WorkflowTaskController {

    private final ApprovalQueryService approvalQueryService;
    private final ApprovalService approvalService;
    private final AiReviewService aiReviewService;

    /** 审批任务分页查询（业务单号/标题/文档名称、任务状态、业务类型） */
    @GetMapping
    @RequiresPermission("workflow:task:view")
    public ApiResponse<PageResult<WorkflowTaskVo>> page(@Valid WorkflowTaskQuery query) {
        return ApiResponse.success(approvalQueryService.page(query, LoginUserContext.require()));
    }

    /** 审批任务详情（弹窗：任务信息 + 文档版本信息 + 附件 + 我能不能处理） */
    @GetMapping("/{id}")
    @RequiresPermission("workflow:task:view")
    public ApiResponse<WorkflowTaskDetailVo> detail(@PathVariable Long id) {
        return ApiResponse.success(approvalQueryService.detail(id, LoginUserContext.require()));
    }

    /** 按需生成该版本的审批辅助摘要与核查提示 */
    @PostMapping("/{id}/ai-review")
    @RequiresPermission("workflow:task:view")
    public ApiResponse<AiReviewResult> aiReview(@PathVariable Long id, HttpServletRequest httpRequest) {
        return ApiResponse.success(aiReviewService.review(id, LoginUserContext.require(), httpRequest));
    }

    /** 审批通过（意见可选） */
    @PostMapping("/{id}/approve")
    @RequiresPermission("workflow:instance:approve")
    public ApiResponse<Void> approve(@PathVariable Long id,
                                     @Valid @RequestBody(required = false) ApprovalOpinionRequest request,
                                     HttpServletRequest httpRequest) {
        approvalService.approve(id, request == null ? null : request.getComment(),
                LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 审批驳回（意见必填，服务端强制） */
    @PostMapping("/{id}/reject")
    @RequiresPermission("workflow:instance:reject")
    public ApiResponse<Void> reject(@PathVariable Long id,
                                    @Valid @RequestBody(required = false) ApprovalOpinionRequest request,
                                    HttpServletRequest httpRequest) {
        approvalService.reject(id, request == null ? null : request.getComment(),
                LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
