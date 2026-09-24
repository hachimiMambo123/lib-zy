package com.twd.doccenter.module.open.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.entity.DocCategoryField;
import com.twd.doccenter.module.document.mapper.DocCategoryFieldMapper;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.file.service.FileService;
import com.twd.doccenter.module.file.service.MinioStorage;
import com.twd.doccenter.module.open.dto.OpenDocumentQuery;
import com.twd.doccenter.module.open.mapper.OpenApiMapper;
import com.twd.doccenter.module.open.vo.OpenCategoryFieldVo;
import com.twd.doccenter.module.open.vo.OpenCategoryNodeVo;
import com.twd.doccenter.module.open.vo.OpenDocumentExtValueVo;
import com.twd.doccenter.module.open.vo.OpenDocumentRowVo;
import com.twd.doccenter.module.open.vo.OpenDocumentVersionVo;
import com.twd.doccenter.module.open.vo.OpenDocumentVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 开放接口的查询实现（需求 M11-001、M11-002、M11-004）。
 *
 * <p>四条约束（AGENTS.md 第 7 节「开放接口」+ 需求 M11 的业务规则）：
 * <ol>
 *   <li><b>免登录</b>：路径 {@code /open/api/**} 在放行清单里，不做身份校验、也不判断文档访问策略，
 *       靠网络访问控制限定调用范围——**不要擅自加鉴权**；</li>
 *   <li><b>只给能用的文档</b>：未删除 + 已发布 + 当前版本原文件上传成功（过滤写在 SQL 的 JOIN 里）；</li>
 *   <li><b>分页有上限</b>：每页默认 100、硬上限 200（由 {@code PageQuery} 的参数校验拒绝越界请求）；</li>
 *   <li><b>临时链接</b>：预览与下载都是 MinIO 预签名地址、短有效期，过期重新查询即可。</li>
 * </ol>
 *
 * <p><b>不写访问日志</b>：开放接口的调用方没有身份（不校验、也无法归属到某个用户），而
 * {@code doc_access_log.operator_user_id} 是不允许为空的——硬写一条只会留下假的操作人。
 * 访问留痕交给网络层的访问日志（需求 M11 明确"建议通过网络访问控制限定调用范围"）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OpenApiService {

    private final OpenApiMapper openApiMapper;
    private final DocCategoryMapper categoryMapper;
    private final DocCategoryFieldMapper categoryFieldMapper;
    private final MinioStorage minioStorage;
    private final FileService fileService;
    private final ObjectMapper objectMapper;

    /**
     * 开放分类树（需求 M11-001）：只含启用分类，每个节点带上该类**可搜索**的自定义字段定义
     * （本级 + 继承；字段编码全局唯一，因此继承不会出现同码冲突）。
     */
    public List<OpenCategoryNodeVo> categoryTree() {
        List<DocCategory> categories = categoryMapper.selectList(Wrappers.<DocCategory>lambdaQuery()
                .eq(DocCategory::getStatus, EnableStatus.ENABLED)
                .orderByAsc(DocCategory::getSortNo)
                .orderByAsc(DocCategory::getId));
        if (categories.isEmpty()) {
            return List.of();
        }

        // 可搜索字段一次全取（启用 + 支持搜索），按分类分组后逐级继承
        Map<Long, List<DocCategoryField>> fieldsByCategory = categoryFieldMapper.selectList(
                        Wrappers.<DocCategoryField>lambdaQuery()
                                .eq(DocCategoryField::getStatus, EnableStatus.ENABLED)
                                .eq(DocCategoryField::getIsSearchable, 1)
                                .orderByAsc(DocCategoryField::getSortNo)
                                .orderByAsc(DocCategoryField::getId))
                .stream()
                .collect(Collectors.groupingBy(DocCategoryField::getCategoryId, LinkedHashMap::new,
                        Collectors.toList()));

        Map<Long, OpenCategoryNodeVo> nodes = new LinkedHashMap<>();
        Map<Long, DocCategory> byId = new LinkedHashMap<>();
        for (DocCategory category : categories) {
            byId.put(category.getId(), category);
            OpenCategoryNodeVo node = new OpenCategoryNodeVo();
            node.setId(category.getId());
            node.setCategoryCode(category.getCategoryCode());
            node.setCategoryName(category.getCategoryName());
            node.setSortNo(category.getSortNo());
            node.setSearchableFields(effectiveFields(category, byId, fieldsByCategory));
            nodes.put(category.getId(), node);
        }

        // 按 parent_id 挂树：启用分类的祖先链一定也是启用的（口径见 docs/待办清单.md 第 37 条），
        // 因此挂不上父节点的只可能是数据被改坏，按根节点挂出，宁可显示在顶层也不静默丢掉
        List<OpenCategoryNodeVo> roots = new ArrayList<>();
        for (DocCategory category : categories) {
            OpenCategoryNodeVo node = nodes.get(category.getId());
            OpenCategoryNodeVo parent = category.getParentId() == null ? null : nodes.get(category.getParentId());
            if (parent == null) {
                roots.add(node);
                continue;
            }
            if (parent.getChildren() == null) {
                parent.setChildren(new ArrayList<>());
            }
            parent.getChildren().add(node);
        }
        return roots;
    }

    /**
     * 组合查询已发布文档（需求 M11-002、M11-004）。
     *
     * <p>自定义字段条件会先校验字段编码是否真实存在：传了个不存在的编码时，只返回空结果会让调用方
     * 以为"确实没有数据"，明确报错更容易定位。
     */
    public PageResult<OpenDocumentVo> pageDocuments(OpenDocumentQuery query) {
        requireKnownExtFields(query.getExtFilters());
        Page<OpenDocumentRowVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        IPage<OpenDocumentRowVo> result = openApiMapper.selectOpenDocumentPage(page, query);

        List<OpenDocumentVo> records = result.getRecords().stream().map(this::toVo).toList();
        attachExtValues(result.getRecords(), records);

        // 分页参数按 pageNum/pageSize 透传（超过硬上限已被参数校验拒绝，不会出现"悄悄截断"）
        return PageResult.of(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    /** 某分类的生效可搜索字段：本级在前，再按"父 → 祖父"的顺序补上继承来的（同码字段不会重复） */
    private List<OpenCategoryFieldVo> effectiveFields(DocCategory category,
                                                      Map<Long, DocCategory> byId,
                                                      Map<Long, List<DocCategoryField>> fieldsByCategory) {
        List<OpenCategoryFieldVo> result = new ArrayList<>();
        Set<Long> seenFieldIds = new LinkedHashSet<>();
        DocCategory current = category;
        int guard = 0;
        while (current != null && guard++ < 32) {
            for (DocCategoryField field : fieldsByCategory.getOrDefault(current.getId(), List.of())) {
                if (seenFieldIds.add(field.getId())) {
                    result.add(toFieldVo(field));
                }
            }
            current = current.getParentId() == null ? null : byId.get(current.getParentId());
        }
        return result;
    }

    private OpenCategoryFieldVo toFieldVo(DocCategoryField field) {
        OpenCategoryFieldVo vo = new OpenCategoryFieldVo();
        vo.setFieldCode(field.getFieldCode());
        vo.setFieldName(field.getFieldName());
        vo.setFieldType(field.getFieldType());
        vo.setOptions(parseOptions(field.getOptionsJson()));
        return vo;
    }

    /** 下拉选项：库里存的是 JSON 数组字符串，解析失败按"没有选项"处理，不让一条脏数据把接口打挂 */
    private List<String> parseOptions(String optionsJson) {
        if (optionsJson == null || optionsJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(optionsJson, new com.fasterxml.jackson.core.type.TypeReference<>() {
            });
        } catch (Exception ex) {
            log.warn("扩展字段的下拉选项解析失败，按空处理：{}", ex.getMessage());
            return List.of();
        }
    }

    /** 自定义字段条件必须给出字段编码与值，且编码必须存在 */
    private void requireKnownExtFields(List<OpenDocumentQuery.ExtFilter> extFilters) {
        if (extFilters == null || extFilters.isEmpty()) {
            return;
        }
        Set<String> knownCodes = categoryFieldMapper.selectList(Wrappers.<DocCategoryField>lambdaQuery())
                .stream().map(DocCategoryField::getFieldCode).collect(Collectors.toSet());
        for (OpenDocumentQuery.ExtFilter filter : extFilters) {
            String fieldCode = filter.getFieldCode() == null ? null : filter.getFieldCode().trim();
            if (fieldCode == null || fieldCode.isEmpty()) {
                throw new BizException("自定义字段条件缺少字段编码");
            }
            if (!knownCodes.contains(fieldCode)) {
                throw new BizException("自定义字段编码不存在：" + fieldCode);
            }
            if (filter.getValue() == null || filter.getValue().isBlank()) {
                throw new BizException("自定义字段条件缺少值：" + fieldCode);
            }
        }
    }

    /** 扁平结果 → 对外结构：当前版本嵌一层，并生成临时预览/下载链接 */
    private OpenDocumentVo toVo(OpenDocumentRowVo row) {
        OpenDocumentVo vo = new OpenDocumentVo();
        vo.setDocumentId(row.getDocumentId());
        vo.setDocNo(row.getDocNo());
        vo.setDocName(row.getDocName());
        vo.setDrawingNo(row.getDrawingNo());
        vo.setCategoryCode(row.getCategoryCode());
        vo.setCategoryName(row.getCategoryName());
        vo.setDeptName(row.getDeptName());
        vo.setOwnerName(row.getOwnerName());
        vo.setConfidentialityLevel(row.getConfidentialityLevel());
        vo.setControlLevel(row.getControlLevel());
        vo.setSourceType(row.getSourceType());
        vo.setKeywords(row.getKeywords());
        vo.setDescription(row.getDescription());
        vo.setEffectiveDate(row.getEffectiveDate());
        vo.setExpiryDate(row.getExpiryDate());
        vo.setUpdatedAt(row.getUpdatedAt());

        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(minioStorage.presignExpireMinutes());
        OpenDocumentVersionVo version = new OpenDocumentVersionVo();
        version.setVersionId(row.getVersionId());
        version.setVersionNo(row.getVersionNo());
        version.setVersionType(row.getVersionType());
        version.setChangeSummary(row.getChangeSummary());
        version.setPublishTime(row.getPublishTime());
        version.setFileName(row.getFileName());
        version.setFileExt(row.getFileExt());
        version.setFileSize(row.getFileSize());
        // 预览优先用版本上的预览件（有转换能力时才有），否则看原文件格式能不能被浏览器直接渲染
        boolean previewByPreviewFile = row.getPreviewObjectKey() != null;
        boolean previewable = previewByPreviewFile || fileService.isPreviewable(row.getFileExt());
        version.setPreviewable(previewable);
        if (previewByPreviewFile) {
            version.setPreviewUrl(minioStorage.presignedGetUrl(row.getPreviewObjectKey(), row.getPreviewFileName(),
                    row.getPreviewContentType(), false));
        } else if (previewable) {
            version.setPreviewUrl(minioStorage.presignedGetUrl(row.getObjectKey(), row.getFileName(),
                    row.getContentType(), false));
        }
        version.setDownloadUrl(minioStorage.presignedGetUrl(row.getObjectKey(), row.getFileName(),
                row.getContentType(), true));
        version.setUrlExpiresAt(expiresAt);
        vo.setCurrentVersion(version);
        return vo;
    }

    /** 扩展字段值按文档分组挂回各自的 VO */
    private void attachExtValues(List<OpenDocumentRowVo> rows, List<OpenDocumentVo> records) {
        if (rows.isEmpty()) {
            return;
        }
        List<Long> documentIds = rows.stream().map(OpenDocumentRowVo::getDocumentId).toList();
        Map<Long, List<OpenDocumentExtValueVo>> grouped = new LinkedHashMap<>();
        for (OpenDocumentExtValueVo value : openApiMapper.selectDocumentExtValues(documentIds)) {
            grouped.computeIfAbsent(value.getDocumentId(), key -> new ArrayList<>()).add(value);
        }
        records.forEach(record -> record.setExtFields(
                grouped.getOrDefault(record.getDocumentId(), List.of())));
        // 没有字段值时给空数组而不是 null，调用方少写一层判空
        records.stream()
                .filter(record -> Objects.isNull(record.getExtFields()))
                .forEach(record -> record.setExtFields(List.of()));
    }
}
