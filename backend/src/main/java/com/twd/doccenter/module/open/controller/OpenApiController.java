package com.twd.doccenter.module.open.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.module.open.dto.OpenDocumentQuery;
import com.twd.doccenter.module.open.service.OpenApiService;
import com.twd.doccenter.module.open.vo.OpenCategoryNodeVo;
import com.twd.doccenter.module.open.vo.OpenDocumentVo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 开放接口（需求 M11-001、M11-002、M11-004）。
 *
 * <p>统一前缀 {@code /open/api}，**免登录**（路径在 {@code app.security.permit-urls} 的放行清单里，
 * 与 {@code /api/health}、登录接口同一处理）。三个调用约束：
 * <ol>
 *   <li><b>不校验调用方身份</b>：需求 M11 的业务规则写明"当前开放接口未校验调用方身份且不判断文档
 *       访问策略，建议通过网络访问控制限定调用范围"。因此这里不引入任何认证方式——
 *       擅自加鉴权会破坏调用方约定（AGENTS.md 第 7 节）；</li>
 *   <li><b>只返回能用的文档</b>：未删除、状态已发布、当前版本原文件上传成功（需求 M11-004）；</li>
 *   <li><b>分页有上限</b>：每页默认 100、硬上限 200，越界由参数校验直接 400 拒绝，
 *       不做会让人误以为"取到了全部"的静默截断。</li>
 * </ol>
 *
 * <p>响应体沿用全站统一的 {@code {code, message, data}} 与分页结构
 * {@code {records, total, pageNum, pageSize}}（需求 M11 说的"按约定请求头与业务响应码返回"，
 * 本项目约定的就是这一套）。
 *
 * <p>线上没有「开放接口」菜单与页面（模块十没有可对照的界面），因此本模块**不新增页面、不新增菜单**，
 * 只提供接口；与模块九（文件服务）同一形态。
 */
@RestController
@RequestMapping("/open/api")
@RequiredArgsConstructor
public class OpenApiController {

    private final OpenApiService openApiService;

    /** 开放分类树：启用分类树 + 每类可搜索的自定义字段定义 */
    @GetMapping("/categories")
    public ApiResponse<List<OpenCategoryNodeVo>> categories() {
        return ApiResponse.success(openApiService.categoryTree());
    }

    /**
     * 组合查询已发布文档（简单条件）。
     *
     * <p>分类编码、文档编号、文档名称与分页都可以直接走查询串，方便调用方先跑通；
     * 带自定义字段条件时用下面的 POST（数组条件放查询串在各客户端的编码方式不一致）。
     */
    @GetMapping("/documents")
    public ApiResponse<PageResult<OpenDocumentVo>> documents(@Valid OpenDocumentQuery query) {
        return ApiResponse.success(openApiService.pageDocuments(query));
    }

    /** 组合查询已发布文档（完整条件，含自定义字段组合） */
    @PostMapping("/documents/query")
    public ApiResponse<PageResult<OpenDocumentVo>> queryDocuments(@Valid @RequestBody OpenDocumentQuery query) {
        return ApiResponse.success(openApiService.pageDocuments(query));
    }
}
