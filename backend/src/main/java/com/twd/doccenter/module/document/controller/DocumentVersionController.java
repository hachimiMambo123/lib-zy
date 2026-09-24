package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.document.service.DocumentVersionService;
import com.twd.doccenter.module.document.vo.DocumentVersionVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 文档版本接口（需求 M05-009、M05-010）。
 *
 * <p>权限标识取线上文档台账里的按钮：上传初版 {@code doc:document:uploadInitial}、
 * 上传新版本 {@code doc:document:uploadVersion}（两者共用一个上传接口，任一命中即放行）、
 * 发布 {@code doc:document:publish}、版本回滚 {@code doc:document:rollback}。
 *
 * <p>文件本身由模块九的通用上传接口先存进对象存储，这里只登记版本号与文件绑定关系；
 * 预览与下载直接用版本里的 {@code fileId} 调模块九的链接接口。
 */
@RestController
@RequestMapping("/api/doc/documents/{documentId}/versions")
@RequiredArgsConstructor
public class DocumentVersionController {

    private final DocumentVersionService documentVersionService;

    /** 版本列表（当前版本排最前） */
    @GetMapping
    @RequiresPermission("doc:document:view")
    public ApiResponse<List<DocumentVersionVo>> list(@PathVariable Long documentId) {
        return ApiResponse.success(documentVersionService.listVersions(documentId, LoginUserContext.require()));
    }

    /** 上传新版本（先调 `/api/files/upload` 拿 fileId，再调这里登记版本） */
    @PostMapping
    @RequiresPermission({"doc:document:uploadInitial", "doc:document:uploadVersion"})
    public ApiResponse<Long> upload(@PathVariable Long documentId,
                                    @RequestBody Map<String, Object> body,
                                    HttpServletRequest httpRequest) {
        return ApiResponse.success(documentVersionService.uploadVersion(
                documentId,
                longValue(body.get("fileId")),
                stringValue(body.get("versionNo")),
                Boolean.TRUE.equals(body.get("bumpMajor")),
                stringValue(body.get("changeSummary")),
                LoginUserContext.require(), httpRequest));
    }

    /** 发布版本（草稿 / 已驳回 → 已发布，并设为当前版本） */
    @PutMapping("/{versionId}/publish")
    @RequiresPermission("doc:document:publish")
    public ApiResponse<Void> publish(@PathVariable Long documentId, @PathVariable Long versionId,
                                     HttpServletRequest httpRequest) {
        documentVersionService.publish(documentId, versionId, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 版本回滚：把历史版本的内容作为新版本产生（不覆盖已发布版本的原文件） */
    @PostMapping("/{versionId}/rollback")
    @RequiresPermission("doc:document:rollback")
    public ApiResponse<Long> rollback(@PathVariable Long documentId, @PathVariable Long versionId,
                                      @RequestBody(required = false) Map<String, String> body,
                                      HttpServletRequest httpRequest) {
        return ApiResponse.success(documentVersionService.rollback(documentId, versionId,
                body == null ? null : body.get("changeSummary"), LoginUserContext.require(), httpRequest));
    }

    /** 重试上传：上传失败的版本重新绑定一个新文件 */
    @PutMapping("/{versionId}/file")
    @RequiresPermission({"doc:document:uploadInitial", "doc:document:uploadVersion"})
    public ApiResponse<Void> retryUpload(@PathVariable Long documentId, @PathVariable Long versionId,
                                         @RequestBody Map<String, Object> body,
                                         HttpServletRequest httpRequest) {
        documentVersionService.retryUpload(documentId, versionId, longValue(body.get("fileId")),
                LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    private Long longValue(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }
}
