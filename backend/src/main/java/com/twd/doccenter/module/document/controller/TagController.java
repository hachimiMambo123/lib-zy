package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.document.dto.TagSaveRequest;
import com.twd.doccenter.module.document.service.TagService;
import com.twd.doccenter.module.document.vo.TagVo;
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
 * 标签管理接口（需求 M05-015 ~ M05-017）。
 *
 * <p>权限标识与「标签管理」页的按钮同名同义：查看 {@code doc:tag:view}、
 * 新增 {@code doc:tag:add}、编辑 {@code doc:tag:edit}、删除 {@code doc:tag:delete}。
 */
@RestController
@RequestMapping("/api/doc/tags")
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;

    /** 标签列表（带使用它的文档数量）；文档新增者可在文档表单中选择标签。 */
    @GetMapping
    @RequiresPermission({"doc:tag:view", "doc:document:add"})
    public ApiResponse<List<TagVo>> list() {
        return ApiResponse.success(tagService.list());
    }

    /** 新增标签 */
    @PostMapping
    @RequiresPermission("doc:tag:add")
    public ApiResponse<Long> create(@Valid @RequestBody TagSaveRequest request,
                                    HttpServletRequest httpRequest) {
        return ApiResponse.success(tagService.create(request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑标签 */
    @PutMapping("/{id}")
    @RequiresPermission("doc:tag:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody TagSaveRequest request,
                                    HttpServletRequest httpRequest) {
        tagService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除标签（还有文档在用则拒绝） */
    @DeleteMapping("/{id}")
    @RequiresPermission("doc:tag:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        tagService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
