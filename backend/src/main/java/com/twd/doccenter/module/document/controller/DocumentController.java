package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.module.document.dto.DocumentQuery;
import com.twd.doccenter.module.document.dto.DocumentSaveRequest;
import com.twd.doccenter.module.document.service.DocumentService;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.document.vo.DocumentDetailVo;
import com.twd.doccenter.module.document.vo.DocumentVo;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 文档台账接口（需求 M05-001 ~ M05-007）。
 *
 * <p>权限标识与「文档台账」页的按钮同名同义：查看 {@code doc:document:view}、
 * 新增 {@code doc:document:add}、编辑 {@code doc:document:edit}、删除 {@code doc:document:delete}、
 * 归档 {@code doc:document:archive}、作废 {@code doc:document:void}、
 * 重新启用 {@code doc:document:enable}。
 *
 * <p>除了权限标识这一层，每个接口在 service 里还会按"部门数据范围 + 文档访问策略 + 动作规则"
 * 再判一次（见 {@code DocumentAccessService}）。
 */
@RestController
@RequestMapping("/api/doc/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    /** 台账分页查询（编号、名称、图号、负责人、部门、状态、分类与扩展字段组合筛选） */
    @GetMapping
    @RequiresPermission("doc:document:view")
    public ApiResponse<PageResult<DocumentVo>> page(@Valid DocumentQuery query) {
        return ApiResponse.success(documentService.page(query, LoginUserContext.require()));
    }

    /**
     * 台账查询（请求体形式）。
     *
     * <p>筛选条件里含"扩展字段条件数组"，用查询串传数组在各客户端的编码方式不一致，
     * 因此复杂查询走请求体；简单查询仍可用上面的 GET。
     */
    @PostMapping("/query")
    @RequiresPermission("doc:document:view")
    public ApiResponse<PageResult<DocumentVo>> query(@Valid @RequestBody DocumentQuery query) {
        return ApiResponse.success(documentService.page(query, LoginUserContext.require()));
    }

    /** 文档详情（摘要 + 概览）；看得见时写一条「查看详情」访问日志 */
    @GetMapping("/{id}")
    @RequiresPermission("doc:document:view")
    public ApiResponse<DocumentDetailVo> detail(@PathVariable Long id, HttpServletRequest httpRequest) {
        return ApiResponse.success(documentService.detail(id, LoginUserContext.require(), httpRequest));
    }

    /** 当前用户对该文档可用的动作（详情页按钮显隐用） */
    @GetMapping("/{id}/access")
    @RequiresPermission("doc:document:view")
    public ApiResponse<DocumentAccessVo> access(@PathVariable Long id) {
        return ApiResponse.success(documentService.access(id, LoginUserContext.require()));
    }

    /**
     * 台账「负责人」下拉候选项（筛选区与新增/编辑抽屉共用）。
     *
     * <p>不复用 {@code GET /api/system/users}：那个接口要 {@code system:user:view}，
     * 只有台账权限的账号会被 403，下拉变成空的（待办清单第 75 条）。
     */
    @GetMapping("/owner-options")
    @RequiresPermission("doc:document:view")
    public ApiResponse<List<PermissionSubjectVo>> ownerOptions(
            @RequestParam(required = false) String keyword) {
        return ApiResponse.success(documentService.ownerOptions(keyword));
    }

    /** 新增文档 */
    @PostMapping
    @RequiresPermission("doc:document:add")
    public ApiResponse<Long> create(@Valid @RequestBody DocumentSaveRequest request,
                                    HttpServletRequest httpRequest) {
        return ApiResponse.success(documentService.create(request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑文档（编号不可改，状态走各自的入口） */
    @PutMapping("/{id}")
    @RequiresPermission("doc:document:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody DocumentSaveRequest request,
                                    HttpServletRequest httpRequest) {
        documentService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 作废文档 */
    @PutMapping("/{id}/void")
    @RequiresPermission("doc:document:void")
    public ApiResponse<Void> voidDocument(@PathVariable Long id,
                                          @RequestBody(required = false) Map<String, String> body,
                                          HttpServletRequest httpRequest) {
        documentService.voidDocument(id, body == null ? null : body.get("reason"),
                LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 归档文档 */
    @PutMapping("/{id}/archive")
    @RequiresPermission("doc:document:archive")
    public ApiResponse<Void> archive(@PathVariable Long id,
                                     @RequestBody(required = false) Map<String, String> body,
                                     HttpServletRequest httpRequest) {
        documentService.archive(id, body == null ? null : body.get("reason"),
                LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 重新启用已作废 / 已归档的文档 */
    @PutMapping("/{id}/enable")
    @RequiresPermission("doc:document:enable")
    public ApiResponse<Void> enable(@PathVariable Long id, HttpServletRequest httpRequest) {
        documentService.enable(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除文档（只有草稿能删，历史资料请归档或作废） */
    @DeleteMapping("/{id}")
    @RequiresPermission("doc:document:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        documentService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 绑定 / 解绑标签（整表覆盖） */
    @PutMapping("/{id}/tags")
    @RequiresPermission("doc:document:edit")
    public ApiResponse<Void> bindTags(@PathVariable Long id,
                                      @RequestBody(required = false) Map<String, java.util.List<Long>> body,
                                      HttpServletRequest httpRequest) {
        documentService.bindTags(id, body == null ? null : body.get("tagIds"),
                LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 台账里给某份文档设置版本规则（「设置文档版本规则」按钮） */
    @PutMapping("/{id}/version-rule")
    @RequiresPermission("doc:document:setVersionRule")
    public ApiResponse<Void> setVersionRule(@PathVariable Long id,
                                            @RequestBody(required = false) Map<String, Long> body,
                                            HttpServletRequest httpRequest) {
        documentService.setVersionRule(id, body == null ? null : body.get("versionRuleId"),
                LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
