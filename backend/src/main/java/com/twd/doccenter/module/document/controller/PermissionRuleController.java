package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.module.document.dto.PermissionRuleQuery;
import com.twd.doccenter.module.document.dto.PermissionRuleSaveRequest;
import com.twd.doccenter.module.document.service.PermissionRuleService;
import com.twd.doccenter.module.document.vo.PermissionRuleVo;
import com.twd.doccenter.module.document.vo.PermissionTargetVo;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 权限规则集中维护接口（需求 M06-003 ~ M06-006）。
 *
 * <p>对应线上「权限规则」页：筛选（目标类型 + 目标）、列表、新增、编辑、删除。
 * 权限标识取该页的四个按钮：{@code doc:permission:view/add/edit/delete}。
 *
 * <p>它与分类管理页里的「添加权限」共用同一套校验（见 {@code PermissionRuleService}），
 * 差别只是目标：这里的目标由用户选（分类或具体文档），分类页里固定为当前分类。
 * 规则改完立即生效——权限判定每次请求都按库里的规则算，不做缓存。
 */
@RestController
@RequestMapping("/api/doc/permission-rules")
@RequiredArgsConstructor
public class PermissionRuleController {

    private final PermissionRuleService permissionRuleService;

    /** 权限规则分页查询 */
    @GetMapping
    @RequiresPermission("doc:permission:view")
    public ApiResponse<PageResult<PermissionRuleVo>> page(@Valid PermissionRuleQuery query) {
        return ApiResponse.success(permissionRuleService.page(query));
    }

    /** 目标候选项：1分类 2文档（「目标选择」下拉用） */
    @GetMapping("/targets")
    @RequiresPermission("doc:permission:view")
    public ApiResponse<List<PermissionTargetVo>> targets(@RequestParam Integer targetType,
                                                        @RequestParam(required = false) String keyword) {
        return ApiResponse.success(permissionRuleService.targets(targetType, keyword));
    }

    /** 新增权限规则 */
    @PostMapping
    @RequiresPermission("doc:permission:add")
    public ApiResponse<Long> create(@Valid @RequestBody PermissionRuleSaveRequest request,
                                    HttpServletRequest httpRequest) {
        return ApiResponse.success(permissionRuleService.create(request.getTargetType(), request.getTargetId(),
                request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑权限规则（目标、主体与动作都可改） */
    @PutMapping("/{id}")
    @RequiresPermission("doc:permission:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody PermissionRuleSaveRequest request,
                                    HttpServletRequest httpRequest) {
        permissionRuleService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除权限规则 */
    @DeleteMapping("/{id}")
    @RequiresPermission("doc:permission:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        permissionRuleService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
