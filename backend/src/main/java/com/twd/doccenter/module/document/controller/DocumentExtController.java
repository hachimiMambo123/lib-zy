package com.twd.doccenter.module.document.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.document.service.DocumentExtService;
import com.twd.doccenter.module.document.vo.DocumentExtValueVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 文档扩展字段值接口（需求 M05-012）。
 *
 * <p>读要 {@code doc:document:view}，写要 {@code doc:document:edit}（扩展字段属于文档元数据，
 * 与线上「编辑元数据」这个动作权限同义）；服务端还会按文档级/分类级权限规则再判一次"可编辑元数据"。
 */
@RestController
@RequestMapping("/api/doc/documents/{documentId}/ext-fields")
@RequiredArgsConstructor
public class DocumentExtController {

    private final DocumentExtService documentExtService;

    /** 文档的扩展字段与值（生效字段 + 已录过值的停用字段） */
    @GetMapping
    @RequiresPermission("doc:document:view")
    public ApiResponse<List<DocumentExtValueVo>> list(@PathVariable Long documentId) {
        return ApiResponse.success(documentExtService.listFields(documentId, LoginUserContext.require()));
    }

    /** 保存扩展字段值：请求体是「字段ID → 值」的映射，值为空表示清空该字段 */
    @PutMapping
    @RequiresPermission("doc:document:edit")
    public ApiResponse<Void> save(@PathVariable Long documentId,
                                  @RequestBody Map<String, String> body,
                                  HttpServletRequest httpRequest) {
        Map<Long, String> values = new LinkedHashMap<>();
        if (body != null) {
            body.forEach((key, value) -> values.put(Long.valueOf(key), value));
        }
        documentExtService.saveValues(documentId, values, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
