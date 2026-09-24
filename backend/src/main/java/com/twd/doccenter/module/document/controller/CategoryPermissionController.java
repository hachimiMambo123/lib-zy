package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.document.dto.PermissionRuleSaveRequest;
import com.twd.doccenter.module.document.service.CategoryPermissionService;
import com.twd.doccenter.module.document.vo.PermissionRuleVo;
import com.twd.doccenter.module.document.vo.PermissionSubjectVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 分类权限规则接口（需求 M04-004）。
 *
 * <p>权限标识取线上「分类管理」页的「分类绑定版本权限规则」按钮：
 * {@code doc:category:bindVersionRule}——线上这个按钮打开的就是「添加权限」弹窗。
 * 分类级规则只做"添加 / 删除 / 查看"：同一主体只能有一条规则，要改就删掉重加（与线上一致）。
 *
 * <p>文档级权限规则（{@code target_type = 2}）与独立的「权限规则」页面属于模块六。
 */
@RestController
@RequestMapping("/api/doc")
@RequiredArgsConstructor
public class CategoryPermissionController {

    private final CategoryPermissionService categoryPermissionService;

    /** 某分类的权限规则列表 */
    @GetMapping("/categories/{categoryId}/permissions")
    @RequiresPermission("doc:category:view")
    public ApiResponse<List<PermissionRuleVo>> list(@PathVariable Long categoryId) {
        return ApiResponse.success(categoryPermissionService.list(categoryId));
    }

    /** 添加一条分类权限规则 */
    @PostMapping("/categories/{categoryId}/permissions")
    @RequiresPermission("doc:category:bindVersionRule")
    public ApiResponse<Long> add(@PathVariable Long categoryId,
                                @Valid @RequestBody PermissionRuleSaveRequest request,
                                HttpServletRequest httpRequest) {
        return ApiResponse.success(categoryPermissionService.add(categoryId, request,
                LoginUserContext.require(), httpRequest));
    }

    /** 删除一条分类权限规则 */
    @DeleteMapping("/categories/{categoryId}/permissions/{ruleId}")
    @RequiresPermission("doc:category:bindVersionRule")
    public ApiResponse<Void> delete(@PathVariable Long categoryId, @PathVariable Long ruleId,
                                   HttpServletRequest httpRequest) {
        categoryPermissionService.delete(categoryId, ruleId, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 主体候选项（角色 / 部门 / 用户），供「添加权限」弹窗的「主体选择」下拉使用 */
    @GetMapping("/permission-subjects")
    @RequiresPermission("doc:category:bindVersionRule")
    public ApiResponse<List<PermissionSubjectVo>> subjects(@RequestParam Integer subjectType,
                                                          @RequestParam(required = false) String keyword) {
        return ApiResponse.success(categoryPermissionService.subjects(subjectType, keyword));
    }
}
