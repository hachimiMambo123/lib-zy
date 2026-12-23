package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.DocStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.constant.PermissionSubjectType;
import com.twd.doccenter.common.constant.PermissionTargetType;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.dto.PermissionRuleQuery;
import com.twd.doccenter.module.document.dto.PermissionRuleSaveRequest;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.entity.DocPermissionRule;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.document.mapper.DocDocumentMapper;
import com.twd.doccenter.module.document.mapper.DocPermissionRuleMapper;
import com.twd.doccenter.module.document.vo.PermissionRuleVo;
import com.twd.doccenter.module.document.vo.PermissionSubjectVo;
import com.twd.doccenter.module.document.vo.PermissionTargetVo;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.entity.SysRole;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.mapper.SysDeptMapper;
import com.twd.doccenter.module.system.mapper.SysRoleMapper;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 文档权限规则（需求 M06-003 ~ M06-006：集中维护与集中授权）。
 *
 * <p>这是权限规则的<b>唯一写入入口</b>：分类管理页的「添加权限」与独立的「权限规则」页
 * 都调用这里（前者把目标固定为当前分类）。两条口径：
 * <ul>
 *   <li><b>变更立即生效</b>：权限判定在每次请求时按库里的规则算，不做缓存，
 *       因此改完规则无需让用户重新登录，也不需要额外通知；</li>
 *   <li><b>同一目标 + 同一主体只有一条规则</b>：唯一索引
 *       {@code (target_type, target_id, subject_type, subject_id)} 兜底，
 *       这里先查一次给出可读提示（编辑时把自己排除在外）。</li>
 * </ul>
 * 文档级规则与分类级规则同时存在时的优先级（文档级优先）在模块五的可见性判定里落地，
 * 模块六负责把规则本身维护正确。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PermissionRuleService {

    private static final String BIZ_CREATE = "PERMISSION_RULE_INSERT";
    private static final String BIZ_UPDATE = "PERMISSION_RULE_UPDATE";
    private static final String BIZ_DELETE = "PERMISSION_RULE_DELETE";

    private final DocPermissionRuleMapper permissionRuleMapper;
    private final DocCategoryMapper categoryMapper;
    private final DocDocumentMapper documentMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysDeptMapper sysDeptMapper;
    private final SysUserMapper sysUserMapper;
    private final OperLogService operLogService;

    /** 权限规则分页查询（集中维护页） */
    public PageResult<PermissionRuleVo> page(PermissionRuleQuery query) {
        Page<PermissionRuleVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        IPage<PermissionRuleVo> result = permissionRuleMapper.selectRulePage(page,
                query.getTargetType(), query.getTargetId());
        return PageResult.of(result);
    }

    /** 新增权限规则（目标类型与目标由调用方决定：分类页固定为分类，集中维护页由用户选） */
    @Transactional
    public Long create(Integer targetType, Long targetId, PermissionRuleSaveRequest request,
                       LoginUser operator, HttpServletRequest httpRequest) {
        requireTargetUsable(targetType, targetId);
        requireSubjectUsable(request.getSubjectType(), request.getSubjectId());
        requireRuleAbsent(targetType, targetId, request.getSubjectType(), request.getSubjectId(), null);

        DocPermissionRule rule = new DocPermissionRule();
        rule.setTargetType(targetType);
        rule.setTargetId(targetId);
        rule.setSubjectType(request.getSubjectType());
        rule.setSubjectId(request.getSubjectId());
        applyActions(rule, request);
        rule.setCreatedBy(operator.getUserId());
        rule.setUpdatedBy(operator.getUserId());
        permissionRuleMapper.insert(rule);

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_CREATE, rule.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增权限规则 ruleId={} targetType={} targetId={} subjectType={} subjectId={} 操作人={}",
                rule.getId(), targetType, targetId, request.getSubjectType(), request.getSubjectId(),
                operator.getUsername());
        return rule.getId();
    }

    /** 编辑权限规则：目标、主体与七个动作都可以改（与「编辑权限规则」抽屉一致） */
    @Transactional
    public void update(Long ruleId, PermissionRuleSaveRequest request, LoginUser operator,
                       HttpServletRequest httpRequest) {
        DocPermissionRule existing = requireRule(ruleId);
        requireTargetWritable(existing.getTargetType(), existing.getTargetId());
        // 目标允许改（集中维护页的目标是可选的下拉）；请求里没带就沿用原目标
        Integer targetType = request.getTargetType() == null ? existing.getTargetType() : request.getTargetType();
        Long targetId = request.getTargetId() == null ? existing.getTargetId() : request.getTargetId();
        requireTargetUsable(targetType, targetId);
        requireSubjectUsable(request.getSubjectType(), request.getSubjectId());
        requireRuleAbsent(targetType, targetId, request.getSubjectType(), request.getSubjectId(), ruleId);

        DocPermissionRule update = new DocPermissionRule();
        update.setId(ruleId);
        update.setTargetType(targetType);
        update.setTargetId(targetId);
        update.setSubjectType(request.getSubjectType());
        update.setSubjectId(request.getSubjectId());
        applyActions(update, request);
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = permissionRuleMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, ruleId, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, ruleId,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("编辑权限规则 ruleId={} targetType={} targetId={} subjectType={} subjectId={} 操作人={}",
                ruleId, targetType, targetId, request.getSubjectType(), request.getSubjectId(),
                operator.getUsername());
    }

    /** 删除权限规则（集中维护页：不限定目标） */
    @Transactional
    public void delete(Long ruleId, LoginUser operator, HttpServletRequest httpRequest) {
        DocPermissionRule rule = requireRule(ruleId);
        requireTargetWritable(rule.getTargetType(), rule.getTargetId());
        permissionRuleMapper.deleteById(ruleId);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_DELETE, ruleId,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除权限规则 ruleId={} targetType={} targetId={} 操作人={}",
                ruleId, rule.getTargetType(), rule.getTargetId(), operator.getUsername());
    }

    /** 主体候选项：1角色 2部门 3用户 */
    public List<PermissionSubjectVo> subjects(Integer subjectType, String keyword) {
        if (Objects.equals(subjectType, PermissionSubjectType.ROLE)) {
            return permissionRuleMapper.selectRoleSubjects();
        }
        if (Objects.equals(subjectType, PermissionSubjectType.DEPT)) {
            return permissionRuleMapper.selectDeptSubjects();
        }
        if (Objects.equals(subjectType, PermissionSubjectType.USER)) {
            return permissionRuleMapper.selectUserSubjects(trimToNull(keyword));
        }
        throw new BizException("主体类型不正确");
    }

    /** 目标候选项：1分类 2文档 */
    public List<PermissionTargetVo> targets(Integer targetType, String keyword) {
        String trimmed = trimToNull(keyword);
        if (Objects.equals(targetType, PermissionTargetType.CATEGORY)) {
            return permissionRuleMapper.selectCategoryTargets(trimmed);
        }
        if (Objects.equals(targetType, PermissionTargetType.DOCUMENT)) {
            return permissionRuleMapper.selectDocumentTargets(trimmed);
        }
        throw new BizException("目标类型不正确");
    }

    private DocPermissionRule requireRule(Long ruleId) {
        DocPermissionRule rule = ruleId == null ? null : permissionRuleMapper.selectById(ruleId);
        if (rule == null) {
            throw new BizException("权限规则不存在或已被删除，请刷新后重试");
        }
        return rule;
    }

    private void requireTargetUsable(Integer targetType, Long targetId) {
        if (targetId == null) {
            throw new BizException("请选择目标");
        }
        if (Objects.equals(targetType, PermissionTargetType.CATEGORY)) {
            DocCategory category = categoryMapper.selectById(targetId);
            if (category == null) {
                throw new BizException("所选分类不存在或已被删除");
            }
            return;
        }
        if (Objects.equals(targetType, PermissionTargetType.DOCUMENT)) {
            DocDocument document = documentMapper.selectById(targetId);
            if (document == null) {
                throw new BizException("所选文档不存在或已被删除");
            }
            requireTargetWritable(targetType, targetId);
            return;
        }
        throw new BizException("目标类型不正确");
    }

    private void requireTargetWritable(Integer targetType, Long targetId) {
        if (!Objects.equals(targetType, PermissionTargetType.DOCUMENT)) return;
        DocDocument document = documentMapper.selectById(targetId);
        if (document == null) throw new BizException("所选文档不存在或已被删除");
        if (Objects.equals(document.getStatus(), DocStatus.ARCHIVED)) {
            throw new BizException("文档已归档，无法编辑");
        }
        if (Objects.equals(document.getStatus(), DocStatus.VOIDED)) {
            throw new BizException("文档已作废，无法编辑");
        }
    }

    /** 主体必须存在且处于启用状态 */
    private void requireSubjectUsable(Integer subjectType, Long subjectId) {
        if (Objects.equals(subjectType, PermissionSubjectType.ROLE)) {
            SysRole role = sysRoleMapper.selectById(subjectId);
            if (role == null || !Objects.equals(role.getStatus(), EnableStatus.ENABLED)) {
                throw new BizException("所选角色不存在或已停用");
            }
            return;
        }
        if (Objects.equals(subjectType, PermissionSubjectType.DEPT)) {
            SysDept dept = sysDeptMapper.selectById(subjectId);
            if (dept == null || !Objects.equals(dept.getStatus(), EnableStatus.ENABLED)) {
                throw new BizException("所选部门不存在或已停用");
            }
            return;
        }
        if (Objects.equals(subjectType, PermissionSubjectType.USER)) {
            SysUser user = sysUserMapper.selectById(subjectId);
            if (user == null || !Objects.equals(user.getStatus(), EnableStatus.ENABLED)) {
                throw new BizException("所选用户不存在或已停用");
            }
            return;
        }
        throw new BizException("主体类型不正确");
    }

    /** 同一目标 + 同一主体只能有一条规则；编辑时排除自己 */
    private void requireRuleAbsent(Integer targetType, Long targetId, Integer subjectType, Long subjectId,
                                   Long excludeRuleId) {
        DocPermissionRule existing = permissionRuleMapper.selectOne(Wrappers.<DocPermissionRule>lambdaQuery()
                .eq(DocPermissionRule::getTargetType, targetType)
                .eq(DocPermissionRule::getTargetId, targetId)
                .eq(DocPermissionRule::getSubjectType, subjectType)
                .eq(DocPermissionRule::getSubjectId, subjectId));
        if (existing != null && !Objects.equals(existing.getId(), excludeRuleId)) {
            throw new BizException("该主体在此目标上已配置过权限");
        }
    }

    private void applyActions(DocPermissionRule rule, PermissionRuleSaveRequest request) {
        rule.setCanView(request.viewOrDefault());
        rule.setCanDownload(request.downloadOrDefault());
        rule.setCanUploadVersion(request.uploadVersionOrDefault());
        rule.setCanEditMeta(request.editMetaOrDefault());
        rule.setCanPublish(request.publishOrDefault());
        rule.setCanApprove(request.approveOrDefault());
        rule.setCanVoid(request.voidOrDefault());
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message,
                      HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.DOCUMENT, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
