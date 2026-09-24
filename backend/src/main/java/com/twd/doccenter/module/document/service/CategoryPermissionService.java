package com.twd.doccenter.module.document.service;

import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.constant.PermissionTargetType;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.dto.PermissionRuleSaveRequest;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.entity.DocPermissionRule;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.document.mapper.DocPermissionRuleMapper;
import com.twd.doccenter.module.document.vo.PermissionRuleVo;
import com.twd.doccenter.module.document.vo.PermissionSubjectVo;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * 分类管理页里的权限规则（需求 M04-004）：目标固定为当前分类的"添加 / 删除 / 查看"。
 *
 * <p>写入实际由 {@link PermissionRuleService} 完成——分类管理页与独立的「权限规则」页共用同一套校验，
 * 这里只多做两件事：确认分类存在、删除时确认规则确实挂在当前分类上
 * （避免用 A 分类的路径删掉 B 分类的规则）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryPermissionService {

    private final DocCategoryMapper categoryMapper;
    private final DocPermissionRuleMapper permissionRuleMapper;
    private final PermissionRuleService permissionRuleService;
    private final OperLogService operLogService;

    /** 某分类的权限规则列表 */
    public List<PermissionRuleVo> list(Long categoryId) {
        requireCategory(categoryId);
        return permissionRuleMapper.selectRules(PermissionTargetType.CATEGORY, categoryId);
    }

    /** 添加一条分类权限规则 */
    public Long add(Long categoryId, PermissionRuleSaveRequest request, LoginUser operator,
                    HttpServletRequest httpRequest) {
        requireCategory(categoryId);
        return permissionRuleService.create(PermissionTargetType.CATEGORY, categoryId, request,
                operator, httpRequest);
    }

    /** 删除一条分类权限规则（只能删当前分类下的） */
    public void delete(Long categoryId, Long ruleId, LoginUser operator, HttpServletRequest httpRequest) {
        requireCategory(categoryId);
        DocPermissionRule rule = ruleId == null ? null : permissionRuleMapper.selectById(ruleId);
        if (rule == null) {
            throw new BizException("权限规则不存在或已被删除，请刷新后重试");
        }
        if (!Objects.equals(rule.getTargetType(), PermissionTargetType.CATEGORY)
                || !Objects.equals(rule.getTargetId(), categoryId)) {
            throw new BizException("该权限规则不属于当前分类，请刷新后重试");
        }
        permissionRuleService.delete(ruleId, operator, httpRequest);
    }

    /** 「主体选择」下拉的候选项：1角色 2部门 3用户 */
    public List<PermissionSubjectVo> subjects(Integer subjectType, String keyword) {
        return permissionRuleService.subjects(subjectType, keyword);
    }

    private DocCategory requireCategory(Long categoryId) {
        DocCategory category = categoryId == null ? null : categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BizException("分类不存在或已被删除，请刷新后重试");
        }
        return category;
    }
}
