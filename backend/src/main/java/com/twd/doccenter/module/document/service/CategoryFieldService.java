package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.constant.FieldType;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.dto.CategoryFieldSaveRequest;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.entity.DocCategoryField;
import com.twd.doccenter.module.document.mapper.DocCategoryFieldMapper;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.document.vo.CategoryFieldVo;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 分类扩展字段（需求 M04-007 ~ M04-009）。
 *
 * <p>口径：
 * <ul>
 *   <li><b>继承</b>：生效字段 = 本级字段（含停用）+ 祖先分类的启用字段；祖先停用的字段不再影响后代；</li>
 *   <li><b>本级才可维护</b>：编辑 / 启停 / 删除都只认"字段定义属于当前分类"的那些行，
 *       继承来的字段要改就去它的来源分类改（线上同样显示"只读"）；</li>
 *   <li><b>字段编码全局唯一且不可改</b>：它是文档扩展字段值的键（表结构约束），编辑接口忽略这个字段；</li>
 *   <li><b>下拉类型必须有选项</b>：类型选成下拉却不给选项，录入时无法选择，属配置错误，直接拦下；</li>
 *   <li><b>有值的字段不能删</b>：已经录过值的字段删掉会让文档数据变成孤儿，提示改为停用。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryFieldService {

    private static final String BIZ_CREATE = "CATEGORY_FIELD_INSERT";
    private static final String BIZ_UPDATE = "CATEGORY_FIELD_UPDATE";
    private static final String BIZ_STATUS = "CATEGORY_FIELD_UPDATE_STATUS";
    private static final String BIZ_DELETE = "CATEGORY_FIELD_DELETE";

    /** 下拉类型的选项上限：再多就不该用"下拉"这种录入了 */
    private static final int MAX_OPTIONS = 100;

    private final DocCategoryMapper categoryMapper;
    private final DocCategoryFieldMapper categoryFieldMapper;
    private final OperLogService operLogService;
    private final ObjectMapper objectMapper;

    /** 生效字段列表（本级 + 继承），用于左侧「扩展字段」表格 */
    public List<CategoryFieldVo> effectiveFields(Long categoryId) {
        requireCategory(categoryId);
        List<CategoryFieldVo> fields = categoryFieldMapper.selectEffectiveFields(categoryId);
        fields.forEach(field -> field.setOptions(parseOptions(field.getOptionsJson())));
        return fields;
    }

    /** 新增本级扩展字段 */
    @Transactional
    public Long create(Long categoryId, CategoryFieldSaveRequest request, LoginUser operator,
                       HttpServletRequest httpRequest) {
        requireCategory(categoryId);
        String fieldCode = request.getFieldCode() == null ? null : request.getFieldCode().trim();
        if (fieldCode == null || fieldCode.isEmpty()) {
            fail(BIZ_CREATE, null, operator, "请输入字段编码", httpRequest);
        }
        requireFieldCodeAvailable(fieldCode);
        String optionsJson = resolveOptionsJson(request);

        DocCategoryField field = new DocCategoryField();
        field.setCategoryId(categoryId);
        field.setFieldCode(fieldCode);
        field.setFieldName(request.getFieldName().trim());
        field.setFieldType(request.getFieldType());
        field.setIsRequired(request.requiredOrDefault());
        field.setIsSearchable(request.searchableOrDefault());
        field.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        field.setOptionsJson(optionsJson);
        field.setStatus(request.statusOrDefault());
        categoryFieldMapper.insert(field);

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_CREATE, field.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增分类扩展字段 fieldId={} categoryId={} code={} 操作人={}",
                field.getId(), categoryId, fieldCode, operator.getUsername());
        return field.getId();
    }

    /** 编辑本级扩展字段（字段编码不可改；类型改成非下拉时会清掉选项） */
    @Transactional
    public void update(Long categoryId, Long fieldId, CategoryFieldSaveRequest request, LoginUser operator,
                       HttpServletRequest httpRequest) {
        DocCategoryField existing = requireLocalField(categoryId, fieldId);
        String optionsJson = resolveOptionsJson(request);

        DocCategoryField update = new DocCategoryField();
        update.setId(fieldId);
        update.setFieldName(request.getFieldName().trim());
        update.setFieldType(request.getFieldType());
        update.setIsRequired(request.requiredOrDefault());
        update.setIsSearchable(request.searchableOrDefault());
        update.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        update.setOptionsJson(optionsJson);
        update.setStatus(request.statusOrDefault());
        int affectedRows = categoryFieldMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, fieldId, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, fieldId,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.debug("编辑分类扩展字段 fieldId={} code={} 操作人={}",
                fieldId, existing.getFieldCode(), operator.getUsername());
    }

    /** 启用 / 停用本级扩展字段（表格行上的「停用 / 启用」按钮） */
    @Transactional
    public void updateStatus(Long categoryId, Long fieldId, Integer status, LoginUser operator,
                             HttpServletRequest httpRequest) {
        DocCategoryField existing = requireLocalField(categoryId, fieldId);
        if (Objects.equals(existing.getStatus(), status)) {
            // 状态没变就不写库、不留日志，避免同状态反复点击刷出一堆无意义的操作日志
            log.debug("扩展字段状态未变化，跳过 fieldId={} status={}", fieldId, status);
            return;
        }
        DocCategoryField update = new DocCategoryField();
        update.setId(fieldId);
        update.setStatus(status);
        int affectedRows = categoryFieldMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_STATUS, fieldId, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_STATUS, fieldId,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("分类扩展字段状态变更 fieldId={} status={} 操作人={}", fieldId, status, operator.getUsername());
    }

    /** 删除本级扩展字段：已有文档录过值的字段拒绝删除，提示改为停用 */
    @Transactional
    public void delete(Long categoryId, Long fieldId, LoginUser operator, HttpServletRequest httpRequest) {
        DocCategoryField existing = requireLocalField(categoryId, fieldId);
        long valueCount = categoryFieldMapper.countFieldValues(fieldId);
        if (valueCount > 0) {
            fail(BIZ_DELETE, fieldId, operator,
                    "该字段已有 " + valueCount + " 份文档录入过值，不能删除；如需停止使用请改为停用", httpRequest);
        }

        categoryFieldMapper.deleteById(fieldId);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_DELETE, fieldId,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除分类扩展字段 fieldId={} code={} 操作人={}",
                fieldId, existing.getFieldCode(), operator.getUsername());
    }

    private DocCategory requireCategory(Long categoryId) {
        DocCategory category = categoryId == null ? null : categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BizException("分类不存在或已被删除，请刷新后重试");
        }
        return category;
    }

    /** 取本级字段：继承来的字段只能去来源分类维护 */
    private DocCategoryField requireLocalField(Long categoryId, Long fieldId) {
        requireCategory(categoryId);
        DocCategoryField field = fieldId == null ? null : categoryFieldMapper.selectById(fieldId);
        if (field == null) {
            throw new BizException("字段不存在或已被删除，请刷新后重试");
        }
        if (!Objects.equals(field.getCategoryId(), categoryId)) {
            throw new BizException("该字段继承自「" + ownerCategoryName(field.getCategoryId())
                    + "」，只读；请到来源分类下维护");
        }
        return field;
    }

    private String ownerCategoryName(Long categoryId) {
        DocCategory owner = categoryId == null ? null : categoryMapper.selectById(categoryId);
        return owner == null ? "已删除的分类" : owner.getCategoryName();
    }

    /** 字段编码全局唯一（创建后不可改）：先查一次给出明确提示，唯一索引仍是并发下的兜底 */
    private void requireFieldCodeAvailable(String fieldCode) {
        DocCategoryField existing = categoryFieldMapper.selectOne(Wrappers.<DocCategoryField>lambdaQuery()
                .eq(DocCategoryField::getFieldCode, fieldCode));
        if (existing != null) {
            throw new BizException("字段编码已存在：" + fieldCode);
        }
    }

    /**
     * 下拉选项处理：下拉类型必须有选项（去重后 1 ~ {@value #MAX_OPTIONS} 项），存成 JSON 数组；
     * 非下拉类型一律置空，避免残留上一次的选项让后来人误解。
     */
    private String resolveOptionsJson(CategoryFieldSaveRequest request) {
        if (!Objects.equals(request.getFieldType(), FieldType.SELECT)) {
            return null;
        }
        List<String> options = request.getOptions() == null ? List.of() : request.getOptions().stream()
                .filter(option -> option != null && !option.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        if (options.isEmpty()) {
            throw new BizException("字段类型为下拉时必须至少配置一个选项");
        }
        if (options.size() > MAX_OPTIONS) {
            throw new BizException("下拉选项不能超过 " + MAX_OPTIONS + " 个");
        }
        try {
            return objectMapper.writeValueAsString(options);
        } catch (Exception ex) {
            throw new BizException("下拉选项格式不正确");
        }
    }

    /** 库存的是 JSON 数组字符串，取出来时转成列表；历史数据格式异常时按"没有选项"处理，不让列表整个报错 */
    private List<String> parseOptions(String optionsJson) {
        if (optionsJson == null || optionsJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(optionsJson, new TypeReference<List<String>>() {
            });
        } catch (Exception ex) {
            log.warn("下拉选项解析失败，按空处理：{}", optionsJson);
            return List.of();
        }
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message, HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.DOCUMENT, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }
}
