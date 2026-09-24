package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.dto.CategorySaveRequest;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.entity.DocCategoryField;
import com.twd.doccenter.module.document.entity.DocPermissionRule;
import com.twd.doccenter.module.document.entity.DocVersionRule;
import com.twd.doccenter.module.document.mapper.DocCategoryFieldMapper;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.document.mapper.DocPermissionRuleMapper;
import com.twd.doccenter.module.document.mapper.DocVersionRuleMapper;
import com.twd.doccenter.module.document.vo.CategoryDetailVo;
import com.twd.doccenter.module.document.vo.CategoryNodeVo;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 文档分类（需求 M04-001 ~ M04-005）。
 *
 * <p>几条口径：
 * <ul>
 *   <li><b>树含停用分类</b>：管理页面要能看见停用节点并改回来，与导航菜单不下发停用节点是两回事；</li>
 *   <li><b>上级分类不可改</b>：与线上一致（新增/编辑弹窗里上级是只读的），要换位置就新建再迁移；</li>
 *   <li><b>启用链不变式</b>：不允许在停用分类下新增子类、也不允许停用还有启用子分类的分类。
 *       这样"启用中的分类，其祖先链全部启用"，模块五给文档选分类时不必再逐级判断；</li>
 *   <li><b>删除前确认无下级、无文档</b>（需求 M04-005），删除时一并清理该分类自己的扩展字段与权限规则
 *       （它们离不开分类，留着只会变成孤儿数据）。</li>
 * </ul>
 * 制造资料的两个固定根分类（品号资料 / 工艺资料）属于本期不做的范围，不实现也不预留。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryService {

    private static final String BIZ_CREATE = "CATEGORY_INSERT";
    private static final String BIZ_UPDATE = "CATEGORY_UPDATE";
    private static final String BIZ_DELETE = "CATEGORY_DELETE";

    /** 根分类的父ID */
    private static final long ROOT_PARENT_ID = 0L;

    /** 权限规则的目标类型：分类 */
    private static final int TARGET_TYPE_CATEGORY = 1;

    private final DocCategoryMapper categoryMapper;
    private final DocCategoryFieldMapper categoryFieldMapper;
    private final DocPermissionRuleMapper permissionRuleMapper;
    private final DocVersionRuleMapper versionRuleMapper;
    private final OperLogService operLogService;

    /**
     * 分类树（含停用分类）。
     *
     * <p>父节点不在结果里时（数据被人工改坏）按根节点挂出，宁可显示在顶层也不静默丢掉一条分类——
     * 与菜单树同口径。
     */
    public List<CategoryNodeVo> tree() {
        List<DocCategory> categories = categoryMapper.selectList(Wrappers.<DocCategory>lambdaQuery()
                .orderByAsc(DocCategory::getSortNo)
                .orderByAsc(DocCategory::getId));

        Map<Long, CategoryNodeVo> nodes = new LinkedHashMap<>();
        for (DocCategory category : categories) {
            nodes.put(category.getId(), toNode(category));
        }
        List<CategoryNodeVo> roots = new ArrayList<>();
        for (CategoryNodeVo node : nodes.values()) {
            CategoryNodeVo parent = node.getParentId() == null ? null : nodes.get(node.getParentId());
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

    /** 分类详情（右侧基础信息区）。按 ID 取不到时返回 404（读接口的资源不存在语义） */
    public CategoryDetailVo detail(Long id) {
        DocCategory category = id == null ? null : categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(ResultCode.NOT_FOUND, "分类不存在或已被删除，请刷新后重试");
        }
        CategoryDetailVo vo = new CategoryDetailVo();
        vo.setId(category.getId());
        vo.setParentId(category.getParentId());
        vo.setParentName(parentName(category.getParentId()));
        vo.setCategoryName(category.getCategoryName());
        vo.setCategoryCode(category.getCategoryCode());
        vo.setVersionRuleId(category.getVersionRuleId());
        vo.setVersionRuleName(versionRuleName(category.getVersionRuleId()));
        vo.setStatus(category.getStatus());
        vo.setSortNo(category.getSortNo());
        return vo;
    }

    /** 新增分类（parentId 为 0 或不传即根分类，来自「新增分类」按钮） */
    @Transactional
    public Long create(CategorySaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        long parentId = request.getParentId() == null ? ROOT_PARENT_ID : request.getParentId();
        DocCategory parent = null;
        if (parentId != ROOT_PARENT_ID) {
            parent = requireCategory(parentId);
            if (Objects.equals(parent.getStatus(), EnableStatus.DISABLED)) {
                fail(BIZ_CREATE, null, operator, "上级分类已停用，请先启用后再新增子分类", httpRequest);
            }
        }
        String categoryCode = request.getCategoryCode().trim();
        requireCategoryCodeAvailable(categoryCode, null);
        requireVersionRuleUsable(request.getVersionRuleId());

        DocCategory category = new DocCategory();
        category.setParentId(parentId);
        category.setCategoryName(request.getCategoryName().trim());
        category.setCategoryCode(categoryCode);
        category.setVersionRuleId(request.getVersionRuleId());
        category.setStatus(request.statusOrDefault());
        category.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        category.setCreatedBy(operator.getUserId());
        category.setUpdatedBy(operator.getUserId());
        categoryMapper.insert(category);

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_CREATE, category.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增分类成功 categoryId={} code={} parentId={} 操作人={}",
                category.getId(), categoryCode, parentId, operator.getUsername());
        return category.getId();
    }

    /** 编辑分类（名称、编码、版本规则、排序、状态；上级不可改） */
    @Transactional
    public void update(Long id, CategorySaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        DocCategory existing = requireCategory(id);
        String categoryCode = request.getCategoryCode().trim();
        requireCategoryCodeAvailable(categoryCode, id);
        requireVersionRuleUsable(request.getVersionRuleId());

        Integer status = request.statusOrDefault();
        boolean disabling = Objects.equals(existing.getStatus(), EnableStatus.ENABLED)
                && Objects.equals(status, EnableStatus.DISABLED);
        if (disabling) {
            long enabledChildren = categoryMapper.selectCount(Wrappers.<DocCategory>lambdaQuery()
                    .eq(DocCategory::getParentId, id)
                    .eq(DocCategory::getStatus, EnableStatus.ENABLED));
            if (enabledChildren > 0) {
                fail(BIZ_UPDATE, id, operator,
                        "该分类下还有 " + enabledChildren + " 个启用中的子分类，请先停用或处理后再停用本分类", httpRequest);
            }
        }

        DocCategory update = new DocCategory();
        update.setId(id);
        update.setCategoryName(request.getCategoryName().trim());
        update.setCategoryCode(categoryCode);
        update.setVersionRuleId(request.getVersionRuleId());
        update.setStatus(status);
        update.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = categoryMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
    }

    /** 删除分类：无下级分类、无文档归属才允许；同级清理该分类的扩展字段与权限规则 */
    @Transactional
    public void delete(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        requireCategory(id);

        List<DocCategory> children = categoryMapper.selectList(Wrappers.<DocCategory>lambdaQuery()
                .eq(DocCategory::getParentId, id));
        if (!children.isEmpty()) {
            fail(BIZ_DELETE, id, operator,
                    "该分类下还有 " + children.size() + " 个下级分类，请先删除或调整下级分类", httpRequest);
        }
        long documentCount = categoryMapper.countDocuments(id);
        if (documentCount > 0) {
            fail(BIZ_DELETE, id, operator,
                    "该分类下还有 " + documentCount + " 个文档，不能删除（可改为停用）", httpRequest);
        }

        // 扩展字段与权限规则都挂在分类上，分类没了它们没有意义；同一事务里一起清掉
        int fieldCount = categoryFieldMapper.delete(Wrappers.<DocCategoryField>lambdaQuery()
                .eq(DocCategoryField::getCategoryId, id));
        int ruleCount = permissionRuleMapper.delete(Wrappers.<DocPermissionRule>lambdaQuery()
                .eq(DocPermissionRule::getTargetType, TARGET_TYPE_CATEGORY)
                .eq(DocPermissionRule::getTargetId, id));

        categoryMapper.deleteById(id);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_DELETE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除分类 categoryId={} 同时清理扩展字段 {} 条、权限规则 {} 条 操作人={}",
                id, fieldCount, ruleCount, operator.getUsername());
    }

    private DocCategory requireCategory(Long id) {
        DocCategory category = id == null ? null : categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException("分类不存在或已被删除，请刷新后重试");
        }
        return category;
    }

    /** 分类编码全局唯一：先查一次给出明确提示，唯一索引仍是并发下的兜底 */
    private void requireCategoryCodeAvailable(String categoryCode, Long excludeId) {
        DocCategory existing = categoryMapper.selectOne(Wrappers.<DocCategory>lambdaQuery()
                .eq(DocCategory::getCategoryCode, categoryCode));
        if (existing != null && !Objects.equals(existing.getId(), excludeId)) {
            throw new BizException("分类编码已存在：" + categoryCode);
        }
    }

    /** 版本规则要么不绑，要么绑一条存在且启用的规则 */
    private void requireVersionRuleUsable(Long versionRuleId) {
        if (versionRuleId == null) {
            return;
        }
        DocVersionRule rule = versionRuleMapper.selectById(versionRuleId);
        if (rule == null) {
            throw new BizException("所选版本规则不存在，请刷新后重试");
        }
        if (Objects.equals(rule.getStatus(), EnableStatus.DISABLED)) {
            throw new BizException("所选版本规则已停用，请另选一条");
        }
    }

    private String parentName(Long parentId) {
        if (parentId == null || parentId == ROOT_PARENT_ID) {
            return "根分类";
        }
        DocCategory parent = categoryMapper.selectById(parentId);
        return parent == null ? "根分类" : parent.getCategoryName();
    }

    private String versionRuleName(Long versionRuleId) {
        if (versionRuleId == null) {
            return null;
        }
        DocVersionRule rule = versionRuleMapper.selectById(versionRuleId);
        return rule == null ? null : rule.getRuleName();
    }

    private CategoryNodeVo toNode(DocCategory category) {
        CategoryNodeVo node = new CategoryNodeVo();
        node.setId(category.getId());
        node.setParentId(category.getParentId());
        node.setCategoryName(category.getCategoryName());
        node.setCategoryCode(category.getCategoryCode());
        node.setStatus(category.getStatus());
        return node;
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message, HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.DOCUMENT, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }
}
