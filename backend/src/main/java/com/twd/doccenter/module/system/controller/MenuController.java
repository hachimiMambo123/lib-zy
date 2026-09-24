package com.twd.doccenter.module.system.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.system.dto.MenuSaveRequest;
import com.twd.doccenter.module.system.service.MenuManageService;
import com.twd.doccenter.module.system.vo.MenuNodeVo;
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
 * 菜单管理接口（需求 M03-013 / M03-014）。
 *
 * <p>权限标识与线上按钮一致：查看 {@code system:menu:view}、新增 {@code system:menu:add}、
 * 编辑 {@code system:menu:edit}、删除 {@code system:menu:delete}。
 *
 * <p>这里的树是"管理视图"（含停用菜单），与登录后下发的导航树
 * （{@code GET /api/auth/menus}，只含启用菜单）用途不同，不要混用。
 */
@RestController
@RequestMapping("/api/system/menus")
@RequiredArgsConstructor
public class MenuController {

    private final MenuManageService menuManageService;

    /** 菜单树（管理视图，含停用菜单与按钮、接口节点） */
    @GetMapping("/tree")
    @RequiresPermission("system:menu:view")
    public ApiResponse<List<MenuNodeVo>> tree() {
        return ApiResponse.success(menuManageService.tree());
    }

    /** 菜单详情 */
    @GetMapping("/{id}")
    @RequiresPermission("system:menu:view")
    public ApiResponse<MenuNodeVo> detail(@PathVariable Long id) {
        return ApiResponse.success(menuManageService.detail(id));
    }

    /** 新增菜单 */
    @PostMapping
    @RequiresPermission("system:menu:add")
    public ApiResponse<Long> create(@Valid @RequestBody MenuSaveRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(menuManageService.create(request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑菜单 */
    @PutMapping("/{id}")
    @RequiresPermission("system:menu:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody MenuSaveRequest request,
                                    HttpServletRequest httpRequest) {
        menuManageService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除菜单（有下级菜单时拒绝） */
    @DeleteMapping("/{id}")
    @RequiresPermission("system:menu:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        menuManageService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
