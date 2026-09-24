package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.audit.entity.DocAccessLog;
import com.twd.doccenter.module.audit.entity.DocChangeLog;
import com.twd.doccenter.module.document.service.DocumentLogService;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 文档详情「审计日志」页签（需求 M05-014）：变更日志与访问日志。
 *
 * <p>这两个页签是文档详情的一部分，因此按 {@code doc:document:view} 放行，另外还要求
 * 当前用户对该文档"可查看"（见 service）；独立的日志审计页面（模块八）另有自己的权限标识。
 */
@RestController
@RequestMapping("/api/doc/documents/{documentId}/logs")
@RequiredArgsConstructor
public class DocumentLogController {

    private final DocumentLogService documentLogService;

    /** 变更日志（按时间倒序） */
    @GetMapping("/change")
    @RequiresPermission("doc:document:view")
    public ApiResponse<List<DocChangeLog>> changeLogs(@PathVariable Long documentId,
                                                      @RequestParam(defaultValue = "50") int limit) {
        return ApiResponse.success(documentLogService.changeLogs(documentId, limit, LoginUserContext.require()));
    }

    /** 访问日志（按时间倒序） */
    @GetMapping("/access")
    @RequiresPermission("doc:document:view")
    public ApiResponse<List<DocAccessLog>> accessLogs(@PathVariable Long documentId,
                                                      @RequestParam(defaultValue = "50") int limit) {
        return ApiResponse.success(documentLogService.accessLogs(documentId, limit, LoginUserContext.require()));
    }
}
