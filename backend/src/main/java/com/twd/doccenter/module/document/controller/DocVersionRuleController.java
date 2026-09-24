package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.dto.EnableStatusRequest;
import com.twd.doccenter.module.document.dto.VersionRuleQuery;
import com.twd.doccenter.module.document.dto.VersionRuleSaveRequest;
import com.twd.doccenter.module.document.service.VersionRuleService;
import com.twd.doccenter.module.document.vo.VersionRuleOptionVo;
import com.twd.doccenter.module.document.vo.VersionRuleVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 版本规则接口（需求 M06-001、M06-002）。
 *
 * <p>权限标识与线上「版本规则」页的按钮同名同义：查看 {@code doc:versionRule:view}、
 * 新增 {@code doc:versionRule:add}、编辑 {@code doc:versionRule:edit}、
 * 启停 {@code doc:versionRule:updateStatus}、删除 {@code doc:versionRule:delete}。
 *
 * <p>{@code /options} 是给分类编辑弹窗用的下拉项，因此额外放行 {@code doc:category:view}
 * （分类查看者要能看到有哪些规则可选）。
 */
@RestController
@RequestMapping("/api/doc/version-rules")
@RequiredArgsConstructor
public class DocVersionRuleController {

    private final VersionRuleService versionRuleService;

    /** 规则分页查询（规则名称、规则编码、规则类型、状态） */
    @GetMapping
    @RequiresPermission("doc:versionRule:view")
    public ApiResponse<PageResult<VersionRuleVo>> page(@Valid VersionRuleQuery query) {
        return ApiResponse.success(versionRuleService.page(query));
    }

    /** 规则详情 */
    @GetMapping("/{id}")
    @RequiresPermission("doc:versionRule:view")
    public ApiResponse<VersionRuleVo> detail(@PathVariable Long id) {
        return ApiResponse.success(versionRuleService.detail(id));
    }

    /** 启用中的规则下拉项（分类/文档绑定规则时使用） */
    @GetMapping("/options")
    @RequiresPermission({"doc:versionRule:view", "doc:category:view"})
    public ApiResponse<List<VersionRuleOptionVo>> options() {
        return ApiResponse.success(versionRuleService.options());
    }

    /** 新增规则 */
    @PostMapping
    @RequiresPermission("doc:versionRule:add")
    public ApiResponse<Long> create(@Valid @RequestBody VersionRuleSaveRequest request,
                                    HttpServletRequest httpRequest) {
        return ApiResponse.success(versionRuleService.create(request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑规则 */
    @PutMapping("/{id}")
    @RequiresPermission("doc:versionRule:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody VersionRuleSaveRequest request,
                                    HttpServletRequest httpRequest) {
        versionRuleService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 启用 / 停用规则 */
    @PutMapping("/{id}/status")
    @RequiresPermission("doc:versionRule:updateStatus")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody EnableStatusRequest request,
                                          HttpServletRequest httpRequest) {
        versionRuleService.updateStatus(id, request.getStatus(), LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除规则（被分类或文档绑定时拒绝） */
    @DeleteMapping("/{id}")
    @RequiresPermission("doc:versionRule:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        versionRuleService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
