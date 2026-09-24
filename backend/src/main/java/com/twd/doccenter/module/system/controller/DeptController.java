package com.twd.doccenter.module.system.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.dto.EnableStatusRequest;
import com.twd.doccenter.module.system.dto.DeptSaveRequest;
import com.twd.doccenter.module.system.service.DeptService;
import com.twd.doccenter.module.system.vo.DeptDetailVo;
import com.twd.doccenter.module.system.vo.DeptTreeVo;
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
 * 部门管理接口（需求 M03-009 ~ M03-012）。
 *
 * <p>权限标识与线上按钮一致：查看 {@code system:dept:view}、新增 {@code system:dept:add}、
 * 编辑 {@code system:dept:edit}、删除 {@code system:dept:delete}、
 * 启停 {@code system:dept:updateStatus}。
 */
@RestController
@RequestMapping("/api/system/depts")
@RequiredArgsConstructor
public class DeptController {

    private final DeptService deptService;

    /** 部门树（左侧树，含停用部门） */
    @GetMapping("/tree")
    @RequiresPermission("system:dept:view")
    public ApiResponse<List<DeptTreeVo>> tree() {
        return ApiResponse.success(deptService.tree());
    }

    /** 部门详情（右侧信息区） */
    @GetMapping("/{id}")
    @RequiresPermission("system:dept:view")
    public ApiResponse<DeptDetailVo> detail(@PathVariable Long id) {
        return ApiResponse.success(deptService.detail(id));
    }

    /** 新增部门（顶级、同级或下级，由 parentId 决定） */
    @PostMapping
    @RequiresPermission("system:dept:add")
    public ApiResponse<Long> create(@Valid @RequestBody DeptSaveRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(deptService.create(request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑部门 */
    @PutMapping("/{id}")
    @RequiresPermission("system:dept:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody DeptSaveRequest request,
                                    HttpServletRequest httpRequest) {
        deptService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 启用 / 停用部门 */
    @PutMapping("/{id}/status")
    @RequiresPermission("system:dept:updateStatus")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody EnableStatusRequest request,
                                          HttpServletRequest httpRequest) {
        deptService.updateStatus(id, request.getStatus(), LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除部门 */
    @DeleteMapping("/{id}")
    @RequiresPermission("system:dept:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        deptService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
