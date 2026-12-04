package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.document.dto.CategorySaveRequest;
import com.twd.doccenter.module.document.service.CategoryService;
import com.twd.doccenter.module.document.vo.CategoryDetailVo;
import com.twd.doccenter.module.document.vo.CategoryNodeVo;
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
 * 分类接口（需求 M04-001 ~ M04-005）。
 *
 * <p>权限标识与「分类管理」页的按钮一一对应：分类树与详情 {@code doc:category:view}、
 * 新增 {@code doc:category:add}、编辑 {@code doc:category:edit}、删除 {@code doc:category:delete}。
 * 扩展字段走 {@code doc:category:fieldConfig}、分类权限走 {@code doc:category:bindVersionRule}，
 * 分别在各自的 controller 里。
 */
@RestController
@RequestMapping("/api/doc/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    /** 分类树：台账查看者可浏览分类，文档新增者可在表单中选择分类。 */
    @GetMapping("/tree")
    @RequiresPermission({"doc:category:view", "doc:document:view", "doc:document:add"})
    public ApiResponse<List<CategoryNodeVo>> tree() {
        return ApiResponse.success(categoryService.tree());
    }

    /** 分类详情（右侧基础信息区） */
    @GetMapping("/{id}")
    @RequiresPermission("doc:category:view")
    public ApiResponse<CategoryDetailVo> detail(@PathVariable Long id) {
        return ApiResponse.success(categoryService.detail(id));
    }

    /** 新增分类（带 parentId 即新增子类） */
    @PostMapping
    @RequiresPermission("doc:category:add")
    public ApiResponse<Long> create(@Valid @RequestBody CategorySaveRequest request,
                                    HttpServletRequest httpRequest) {
        return ApiResponse.success(categoryService.create(request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑分类（名称、编码、版本规则、排序、状态；上级不可改） */
    @PutMapping("/{id}")
    @RequiresPermission("doc:category:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody CategorySaveRequest request,
                                    HttpServletRequest httpRequest) {
        categoryService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除分类（无下级分类、无文档归属才允许） */
    @DeleteMapping("/{id}")
    @RequiresPermission("doc:category:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        categoryService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
