package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.dto.EnableStatusRequest;
import com.twd.doccenter.module.document.dto.CategoryFieldSaveRequest;
import com.twd.doccenter.module.document.service.CategoryFieldService;
import com.twd.doccenter.module.document.vo.CategoryFieldVo;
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
 * 分类扩展字段接口（需求 M04-007 ~ M04-009）。
 *
 * <p>权限标识取「分类管理」页的「分类自定义字段配置」按钮：{@code doc:category:fieldConfig}。
 * 编辑 / 启停 / 删除只对<b>本级</b>字段生效，继承来的字段由 service 拒绝。
 */
@RestController
@RequestMapping("/api/doc/categories/{categoryId}/fields")
@RequiredArgsConstructor
public class CategoryFieldController {

    private final CategoryFieldService categoryFieldService;

    /** 生效字段列表（本级 + 祖先继承）；台账查看者可读取它来构造扩展字段筛选项。 */
    @GetMapping
    @RequiresPermission({"doc:category:view", "doc:document:view"})
    public ApiResponse<List<CategoryFieldVo>> list(@PathVariable Long categoryId) {
        return ApiResponse.success(categoryFieldService.effectiveFields(categoryId));
    }

    /** 新增本级扩展字段 */
    @PostMapping
    @RequiresPermission("doc:category:fieldConfig")
    public ApiResponse<Long> create(@PathVariable Long categoryId,
                                    @Valid @RequestBody CategoryFieldSaveRequest request,
                                    HttpServletRequest httpRequest) {
        return ApiResponse.success(categoryFieldService.create(categoryId, request,
                LoginUserContext.require(), httpRequest));
    }

    /** 编辑本级扩展字段（字段编码不可改） */
    @PutMapping("/{fieldId}")
    @RequiresPermission("doc:category:fieldConfig")
    public ApiResponse<Void> update(@PathVariable Long categoryId, @PathVariable Long fieldId,
                                    @Valid @RequestBody CategoryFieldSaveRequest request,
                                    HttpServletRequest httpRequest) {
        categoryFieldService.update(categoryId, fieldId, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 启用 / 停用本级扩展字段 */
    @PutMapping("/{fieldId}/status")
    @RequiresPermission("doc:category:fieldConfig")
    public ApiResponse<Void> updateStatus(@PathVariable Long categoryId, @PathVariable Long fieldId,
                                          @Valid @RequestBody EnableStatusRequest request,
                                          HttpServletRequest httpRequest) {
        categoryFieldService.updateStatus(categoryId, fieldId, request.getStatus(),
                LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除本级扩展字段（已录过值的字段拒绝删除） */
    @DeleteMapping("/{fieldId}")
    @RequiresPermission("doc:category:fieldConfig")
    public ApiResponse<Void> delete(@PathVariable Long categoryId, @PathVariable Long fieldId,
                                    HttpServletRequest httpRequest) {
        categoryFieldService.delete(categoryId, fieldId, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
