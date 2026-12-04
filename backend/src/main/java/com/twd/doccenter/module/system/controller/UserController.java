package com.twd.doccenter.module.system.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.dto.EnableStatusRequest;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.system.dto.AssignRoleRequest;
import com.twd.doccenter.module.system.dto.UserCreateRequest;
import com.twd.doccenter.module.system.dto.UserQuery;
import com.twd.doccenter.module.system.dto.UserUpdateRequest;
import com.twd.doccenter.module.system.service.UserImportService;
import com.twd.doccenter.module.system.service.UserService;
import com.twd.doccenter.module.system.vo.UserDetailVo;
import com.twd.doccenter.module.system.vo.UserImportResultVo;
import com.twd.doccenter.module.system.vo.UserVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.LoginUser;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 用户管理接口（需求 M03-001 ~ M03-008）。
 *
 * <p>权限标识与菜单里的按钮权限一致：
 * 查询 {@code system:user:view}、新增 {@code system:user:add}、编辑 {@code system:user:edit}、
 * 删除 {@code system:user:delete}、重置密码 {@code system:user:resetPassword}、
 * 启停 {@code system:user:updateStatus}、分配角色 {@code system:user:assignRole}。
 * 前端据此控制按钮显隐，服务端在这里再校验一次——前端隐藏不是权限。
 */
@RestController
@RequestMapping("/api/system/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserImportService userImportService;

    /** 分页查询用户 */
    @GetMapping
    @RequiresPermission("system:user:view")
    public ApiResponse<PageResult<UserVo>> page(@Valid UserQuery query) {
        return ApiResponse.success(userService.page(query));
    }

    /** 用户详情 */
    @GetMapping("/{id}")
    @RequiresPermission("system:user:view")
    public ApiResponse<UserDetailVo> detail(@PathVariable Long id) {
        return ApiResponse.success(userService.detail(id));
    }

    /** 该用户已分配的角色ID集合（「分配角色」弹窗回显） */
    @GetMapping("/{id}/roles")
    @RequiresPermission("system:user:view")
    public ApiResponse<List<Long>> roles(@PathVariable Long id) {
        return ApiResponse.success(userService.roleList(id));
    }

    /** 新增用户 */
    @PostMapping
    @RequiresPermission("system:user:add")
    public ApiResponse<Long> create(@Valid @RequestBody UserCreateRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(userService.create(request, requireSuperAdmin(), httpRequest));
    }

    /** 编辑用户 */
    @PutMapping("/{id}")
    @RequiresPermission("system:user:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request,
                                    HttpServletRequest httpRequest) {
        userService.update(id, request, requireSuperAdmin(), httpRequest);
        return ApiResponse.success();
    }

    /** 启用 / 停用账号 */
    @PutMapping("/{id}/status")
    @RequiresPermission("system:user:updateStatus")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody EnableStatusRequest request,
                                          HttpServletRequest httpRequest) {
        userService.updateStatus(id, request.getStatus(), requireSuperAdmin(), httpRequest);
        return ApiResponse.success();
    }

    /** 重置密码为默认密码 */
    @PutMapping("/{id}/password/reset")
    @RequiresPermission("system:user:resetPassword")
    public ApiResponse<Void> resetPassword(@PathVariable Long id, HttpServletRequest httpRequest) {
        userService.resetPassword(id, requireSuperAdmin(), httpRequest);
        return ApiResponse.success();
    }

    /** 分配角色（整表覆盖） */
    @PutMapping("/{id}/roles")
    @RequiresPermission("system:user:assignRole")
    public ApiResponse<Void> assignRoles(@PathVariable Long id, @Valid @RequestBody AssignRoleRequest request,
                                         HttpServletRequest httpRequest) {
        userService.assignRoles(id, request, requireSuperAdmin(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除用户 */
    @DeleteMapping("/{id}")
    @RequiresPermission("system:user:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        userService.delete(id, requireSuperAdmin(), httpRequest);
        return ApiResponse.success();
    }

    /**
     * 用户批量导入（Excel）。
     *
     * <p>权限沿用「新增用户」的标识：导入就是批量新增，没有单独的导入权限标识。
     * 校验不通过时整批不导入，只返回每行的原因（正文见 {@code UserImportService}）。
     */
    @PostMapping("/import")
    @RequiresPermission("system:user:add")
    public ApiResponse<UserImportResultVo> importUsers(@RequestPart("file") MultipartFile file,
                                                       HttpServletRequest httpRequest) {
        if (file == null) {
            throw new BizException("请选择要导入的表格文件");
        }
        return ApiResponse.success(userImportService.importUsers(file, requireSuperAdmin(), httpRequest));
    }

    /** 用户管理写操作仅允许系统超级管理员，避免仅依赖前端隐藏按钮。 */
    private LoginUser requireSuperAdmin() {
        LoginUser user = LoginUserContext.require();
        if (!user.isAdmin()) {
            throw new BizException("仅超级管理员可执行用户管理操作");
        }
        return user;
    }
}
