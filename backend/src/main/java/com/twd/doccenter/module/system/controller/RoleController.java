package com.twd.doccenter.module.system.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.dto.EnableStatusRequest;
import com.twd.doccenter.module.system.dto.AssignDeptScopeRequest;
import com.twd.doccenter.module.system.dto.AssignMenuRequest;
import com.twd.doccenter.module.system.dto.RoleQuery;
import com.twd.doccenter.module.system.dto.RoleSaveRequest;
import com.twd.doccenter.module.system.service.RoleService;
import com.twd.doccenter.module.system.vo.RoleVo;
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
 * 角色管理接口（需求 M03-015 ~ M03-019）。
 *
 * <p>权限标识与线上按钮一致：查看 {@code system:role:view}、新增 {@code system:role:add}、
 * 编辑 {@code system:role:edit}、删除 {@code system:role:delete}、
 * 启停 {@code system:role:updateStatus}、分配菜单 {@code system:role:assignMenu}、
 * 分配部门范围 {@code system:role:assignDeptScope}。
 *
 * <p>{@code /options} 放在 {@code /{id}} 之前声明：路径段是字面量，Spring 会优先命中它，
 * 不会被 {@code /{id}} 抢走（否则 "options" 会被当成ID去转数字）。
 */
@RestController
@RequestMapping("/api/system/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    /** 分页查询角色 */
    @GetMapping
    @RequiresPermission("system:role:view")
    public ApiResponse<PageResult<RoleVo>> page(@Valid RoleQuery query) {
        return ApiResponse.success(roleService.page(query));
    }

    /** 启用角色下拉选项（用户分配角色、用户表单里的角色多选共用） */
    @GetMapping("/options")
    @RequiresPermission("system:role:view")
    public ApiResponse<List<RoleVo>> options() {
        return ApiResponse.success(roleService.enabledRoles());
    }

    /** 角色详情 */
    @GetMapping("/{id}")
    @RequiresPermission("system:role:view")
    public ApiResponse<RoleVo> detail(@PathVariable Long id) {
        return ApiResponse.success(roleService.detail(id));
    }

    /** 角色已授权的菜单ID集合（「分配菜单」抽屉回显） */
    @GetMapping("/{id}/menus")
    @RequiresPermission("system:role:view")
    public ApiResponse<List<Long>> menus(@PathVariable Long id) {
        return ApiResponse.success(roleService.menuList(id));
    }

    /** 角色已授权的部门ID集合（「分配部门范围」抽屉回显） */
    @GetMapping("/{id}/dept-scopes")
    @RequiresPermission("system:role:view")
    public ApiResponse<List<Long>> deptScopes(@PathVariable Long id) {
        return ApiResponse.success(roleService.deptScopeList(id));
    }

    /** 新增角色 */
    @PostMapping
    @RequiresPermission("system:role:add")
    public ApiResponse<Long> create(@Valid @RequestBody RoleSaveRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(roleService.create(request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑角色基础信息 */
    @PutMapping("/{id}")
    @RequiresPermission("system:role:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody RoleSaveRequest request,
                                    HttpServletRequest httpRequest) {
        roleService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 启用 / 停用角色 */
    @PutMapping("/{id}/status")
    @RequiresPermission("system:role:updateStatus")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody EnableStatusRequest request,
                                          HttpServletRequest httpRequest) {
        roleService.updateStatus(id, request.getStatus(), LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 分配菜单范围（整表覆盖） */
    @PutMapping("/{id}/menus")
    @RequiresPermission("system:role:assignMenu")
    public ApiResponse<Void> assignMenus(@PathVariable Long id, @Valid @RequestBody AssignMenuRequest request,
                                         HttpServletRequest httpRequest) {
        roleService.assignMenus(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 分配部门范围（整表覆盖） */
    @PutMapping("/{id}/dept-scopes")
    @RequiresPermission("system:role:assignDeptScope")
    public ApiResponse<Void> assignDeptScopes(@PathVariable Long id,
                                              @Valid @RequestBody AssignDeptScopeRequest request,
                                              HttpServletRequest httpRequest) {
        roleService.assignDeptScopes(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除角色（有用户仍绑定时拒绝） */
    @DeleteMapping("/{id}")
    @RequiresPermission("system:role:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        roleService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
