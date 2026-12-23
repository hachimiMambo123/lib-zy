package com.twd.doccenter.module.file.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.file.dto.FileQuery;
import com.twd.doccenter.module.file.service.FileService;
import com.twd.doccenter.module.file.service.FileContentRecognitionService;
import com.twd.doccenter.module.file.vo.DocFileVo;
import com.twd.doccenter.module.file.vo.FileObjectVo;
import com.twd.doccenter.module.file.vo.FileUrlVo;
import com.twd.doccenter.module.file.vo.ContentRecognitionVo;
import com.twd.doccenter.module.file.vo.UploadPolicyVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 文件服务接口（需求 M09-001 ~ M09-004）。
 *
 * <p>权限标识与文档模块的按钮一一对应：
 * <ul>
 *   <li>上传：{@code doc:document:uploadInitial} 上传初版、{@code doc:document:uploadVersion}
 *       上传新版本、{@code doc:document:replaceFile} 替换版本文件——三个按钮共用同一个上传接口，
 *       任一命中即放行；</li>
 *   <li>查看文件：{@code doc:document:view}；</li>
 *   <li>在线预览：{@code doc:document:preview}；</li>
 *   <li>下载：{@code doc:document:download}。</li>
 * </ul>
 * 前端按钮按同一套标识显隐，服务端再校验一次。
 */
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;
    private final FileContentRecognitionService contentRecognitionService;

    /** 上传约束：允许的后缀与单文件大小上限（上传组件用来设置 accept 与提示文案） */
    @GetMapping("/upload-policy")
    @RequiresPermission({"doc:document:uploadInitial", "doc:document:uploadVersion", "doc:document:replaceFile"})
    public ApiResponse<UploadPolicyVo> uploadPolicy() {
        return ApiResponse.success(fileService.uploadPolicy());
    }

    /** 通用文件上传（multipart，字段名 {@code file}） */
    @PostMapping("/upload")
    @RequiresPermission({"doc:document:uploadInitial", "doc:document:uploadVersion", "doc:document:replaceFile"})
    public ApiResponse<FileObjectVo> upload(@RequestPart("file") MultipartFile file, HttpServletRequest httpRequest) {
        if (file == null) {
            throw new BizException("请选择要上传的文件");
        }
        return ApiResponse.success(fileService.upload(file, LoginUserContext.require(), httpRequest));
    }

    /** Upload-time content recognition; results are suggestions and never update document data. */
    @PostMapping("/{id}/recognition")
    @RequiresPermission({"doc:document:uploadInitial", "doc:document:uploadVersion", "doc:document:replaceFile"})
    public ApiResponse<ContentRecognitionVo> recognize(@PathVariable Long id) {
        return ApiResponse.success(contentRecognitionService.recognize(id, LoginUserContext.require()));
    }

    /** 按文档或版本查文件（两个条件至少给一个，都给时按交集） */
    @GetMapping
    @RequiresPermission("doc:document:view")
    public ApiResponse<List<DocFileVo>> query(FileQuery query) {
        return ApiResponse.success(fileService.queryFiles(query, LoginUserContext.require()));
    }

    /** 文件详情：按文件编号查 */
    @GetMapping("/{id}")
    @RequiresPermission("doc:document:view")
    public ApiResponse<FileObjectVo> detail(@PathVariable Long id) {
        return ApiResponse.success(fileService.detail(id, LoginUserContext.require()));
    }

    /** 在线预览链接（不可预览的格式返回 400 并提示下载） */
    @GetMapping("/{id}/preview-url")
    @RequiresPermission("doc:document:preview")
    public ApiResponse<FileUrlVo> previewUrl(@PathVariable Long id, HttpServletRequest httpRequest) {
        return ApiResponse.success(fileService.previewUrl(id, LoginUserContext.require(), httpRequest));
    }

    /** 下载链接（带原始文件名的附件形式） */
    @GetMapping("/{id}/download-url")
    @RequiresPermission("doc:document:download")
    public ApiResponse<FileUrlVo> downloadUrl(@PathVariable Long id, HttpServletRequest httpRequest) {
        return ApiResponse.success(fileService.downloadUrl(id, LoginUserContext.require(), httpRequest));
    }
}
