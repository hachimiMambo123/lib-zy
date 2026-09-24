package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.FieldType;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.entity.DocDocumentExt;
import com.twd.doccenter.module.document.mapper.DocDocumentExtMapper;
import com.twd.doccenter.module.document.vo.CategoryFieldVo;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.document.vo.DocumentExtValueVo;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 文档扩展字段值（需求 M05-012、M04-009）。
 *
 * <p>字段定义来自分类（本级 + 继承，模块四算好），值只属于本文档：定义可继承、值不继承。
 * 保存用 upsert 语义，值清空时删掉那一行（不留空值行，列表筛选也不会被空串干扰）。
 *
 * <p>值按类型校验（与字段定义的类型对齐）：数字要能解析、布尔只认 true/false（以及 1/0）、
 * 下拉必须是配置过的选项、日期要是合法日期。**必填校验不在这里**——需求 M04 的口径是
 * "必填字段在保存文档或提交审批前补齐"，因此保存时允许先留空、由提交审批（模块七）时统一拦。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentExtService {

    private static final String BIZ_UPDATE = "DOCUMENT_EXT_UPDATE";

    private final DocDocumentExtMapper documentExtMapper;
    private final DocumentService documentService;
    private final CategoryFieldService categoryFieldService;
    private final OperLogService operLogService;

    /**
     * 文档的扩展字段与值：生效字段（启用中的）+ 已经录过值的停用字段。
     *
     * <p>停用字段保留展示是为了不让历史数据凭空消失，但页面上标成"停用"、只读。
     */
    public List<DocumentExtValueVo> listFields(Long documentId, LoginUser user) {
        DocDocument document = documentService.requireVisibleDocument(documentId, user);
        Map<Long, String> values = valuesOf(documentId);
        List<DocumentExtValueVo> result = new ArrayList<>();
        for (CategoryFieldVo field : categoryFieldService.effectiveFields(document.getCategoryId())) {
            boolean hasValue = values.containsKey(field.getId());
            if (!Objects.equals(field.getStatus(), 1) && !hasValue) {
                continue;
            }
            DocumentExtValueVo vo = new DocumentExtValueVo();
            vo.setFieldId(field.getId());
            vo.setFieldCode(field.getFieldCode());
            vo.setFieldName(field.getFieldName());
            vo.setFieldType(field.getFieldType());
            vo.setIsRequired(field.getIsRequired());
            vo.setIsSearchable(field.getIsSearchable());
            vo.setOptions(field.getOptions());
            vo.setOwnerCategoryId(field.getOwnerCategoryId());
            vo.setOwnerCategoryName(field.getOwnerCategoryName());
            vo.setInherited(field.getInherited());
            vo.setValue(values.get(field.getId()));
            result.add(vo);
        }
        return result;
    }

    /**
     * 必填扩展字段的缺口：返回第一条"必填但值为空"的字段名，全部填齐时返回 {@code null}。
     *
     * <p>保存文档时不拦（可以先建记录再补资料），提交审批前用这个方法统一拦下——
     * 需求 M04-009 的口径是"必填字段在保存文档或提交审批前补齐"。停用的字段不再要求录入。
     */
    public String firstMissingRequiredField(DocDocument document) {
        Map<Long, String> values = valuesOf(document.getId());
        for (CategoryFieldVo field : categoryFieldService.effectiveFields(document.getCategoryId())) {
            if (!Objects.equals(field.getStatus(), 1) || !Objects.equals(field.getIsRequired(), 1)) {
                continue;
            }
            String value = values.get(field.getId());
            if (value == null || value.isBlank()) {
                return field.getFieldName();
            }
        }
        return null;
    }

    /** 保存扩展字段值（只保存本次提交的字段；值为空的删掉那一行） */    @Transactional
    public void saveValues(Long documentId, Map<Long, String> values, LoginUser user,
                           HttpServletRequest httpRequest) {
        DocDocument document = documentService.requireVisibleDocument(documentId, user);
        documentService.requireAction(document, user, DocumentAccessVo::getCanEditMeta,
                "没有编辑该文档扩展字段的权限");
        if (values == null || values.isEmpty()) {
            return;
        }

        List<CategoryFieldVo> fields = categoryFieldService.effectiveFields(document.getCategoryId());
        Map<Long, CategoryFieldVo> fieldById = new LinkedHashMap<>();
        fields.forEach(field -> fieldById.put(field.getId(), field));

        for (Map.Entry<Long, String> entry : values.entrySet()) {
            CategoryFieldVo field = fieldById.get(entry.getKey());
            if (field == null) {
                throw new BizException("字段不存在或不属于当前文档的分类，请刷新后重试");
            }
            String value = normalize(entry.getValue());
            if (value != null) {
                validateValue(field, value);
            }
            upsertValue(documentId, field.getId(), value);
        }

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, documentId,
                user.getUserId(), user.getRealName(), httpRequest);
        log.debug("保存文档扩展字段 docId={} 字段数={} 操作人={}", documentId, values.size(), user.getUsername());
    }

    private Map<Long, String> valuesOf(Long documentId) {
        List<DocDocumentExt> rows = documentExtMapper.selectList(Wrappers.<DocDocumentExt>lambdaQuery()
                .eq(DocDocumentExt::getDocumentId, documentId));
        Map<Long, String> values = new LinkedHashMap<>();
        rows.forEach(row -> values.put(row.getFieldId(), row.getFieldValue()));
        return values;
    }

    private void upsertValue(Long documentId, Long fieldId, String value) {
        DocDocumentExt existing = documentExtMapper.selectOne(Wrappers.<DocDocumentExt>lambdaQuery()
                .eq(DocDocumentExt::getDocumentId, documentId)
                .eq(DocDocumentExt::getFieldId, fieldId));
        if (value == null) {
            if (existing != null) {
                documentExtMapper.deleteById(existing.getId());
            }
            return;
        }
        if (existing == null) {
            DocDocumentExt row = new DocDocumentExt();
            row.setDocumentId(documentId);
            row.setFieldId(fieldId);
            row.setFieldValue(value);
            documentExtMapper.insert(row);
            return;
        }
        DocDocumentExt update = new DocDocumentExt();
        update.setId(existing.getId());
        update.setFieldValue(value);
        documentExtMapper.updateById(update);
    }

    /** 按字段类型校验值；下拉必须是配置过的选项之一 */
    private void validateValue(CategoryFieldVo field, String value) {
        Integer type = field.getFieldType();
        if (Objects.equals(type, FieldType.NUMBER)) {
            try {
                new BigDecimal(value);
            } catch (NumberFormatException ex) {
                throw new BizException("字段「" + field.getFieldName() + "」必须是数字");
            }
            return;
        }
        if (Objects.equals(type, FieldType.BOOLEAN)) {
            List<String> allowed = List.of("true", "false", "1", "0", "是", "否");
            if (!allowed.contains(value.toLowerCase())) {
                throw new BizException("字段「" + field.getFieldName() + "」只能是 true / false");
            }
            return;
        }
        if (Objects.equals(type, FieldType.DATE)) {
            try {
                LocalDate.parse(value);
            } catch (Exception ex) {
                throw new BizException("字段「" + field.getFieldName() + "」的日期格式不正确（yyyy-MM-dd）");
            }
            return;
        }
        if (Objects.equals(type, FieldType.SELECT)) {
            List<String> options = field.getOptions() == null ? List.of() : field.getOptions();
            if (!options.contains(value)) {
                throw new BizException("字段「" + field.getFieldName() + "」的值不在可选项里");
            }
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
