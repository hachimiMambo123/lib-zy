package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.AccessPolicy;
import com.twd.doccenter.common.constant.DocStatus;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.PermissionSubjectType;
import com.twd.doccenter.common.constant.PermissionTargetType;
import com.twd.doccenter.common.constant.YesNo;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.entity.DocPermissionRule;
import com.twd.doccenter.module.document.mapper.DocPermissionRuleMapper;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.entity.SysRole;
import com.twd.doccenter.module.system.entity.SysRoleDeptScope;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.entity.SysUserRole;
import com.twd.doccenter.module.system.mapper.SysDeptMapper;
import com.twd.doccenter.module.system.mapper.SysRoleDeptScopeMapper;
import com.twd.doccenter.module.system.mapper.SysRoleMapper;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.module.system.mapper.SysUserRoleMapper;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 文档可见性与动作判定。
 *
 * <p>三层里的第三层在这里落地：
 * <ol>
 *   <li><b>部门数据范围</b>（{@code sys_role.data_scope}）：本人 / 本部门 / 本部门及下级 / 全部 /
 *       自定义部门。多个角色取并集——只要有一个角色给到"全部数据"就不再按部门过滤；</li>
 *   <li><b>文档访问策略</b>：公开的只要在数据范围内就能看与下载；继承分类的看分类级规则、
 *       自定义的看文档级规则；</li>
 *   <li><b>动作粒度</b>：查看、下载、上传版本、编辑元数据、发布、审核、作废/归档，
 *       逐项按规则里的七个开关判断，命中任意一条即授予。</li>
 * </ol>
 *
 * <p>两条收紧的口径：
 * <ul>
 *   <li><b>没有配置规则的文档看不见</b>：继承分类 / 自定义策略下一旦没有任何规则授予"查看"，
 *       文档对非超管不可见（失败关闭，而不是失败打开）；</li>
 *   <li><b>只有草稿能删</b>：已发布 / 归档 / 作废的文档按"历史资料优先归档或作废、不要用删除代替"
 *       处理，删除接口会明确拒绝。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentAccessService {

    /** 全部数据范围 */
    private static final int DATA_SCOPE_ALL = 4;

    /** 本人数据范围 */
    private static final int DATA_SCOPE_SELF = 1;

    /** 本部门数据范围 */
    private static final int DATA_SCOPE_DEPT = 2;

    /** 本部门及下级数据范围 */
    private static final int DATA_SCOPE_DEPT_AND_CHILDREN = 3;

    /** 自定义部门数据范围 */
    private static final int DATA_SCOPE_CUSTOM_DEPT = 5;

    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysRoleDeptScopeMapper sysRoleDeptScopeMapper;
    private final SysDeptMapper sysDeptMapper;
    private final SysUserMapper sysUserMapper;
    private final DocPermissionRuleMapper permissionRuleMapper;

    /** 组装查询用的过滤条件（台账列表与详情共用） */
    public DocumentAccessFilter buildFilter(LoginUser user) {
        DocumentAccessFilter filter = new DocumentAccessFilter();
        filter.setUserId(user.getUserId());
        if (user.isAdmin()) {
            filter.setAdmin(true);
            filter.setAllDepts(true);
            filter.setDeptIds(List.of());
            filter.setRoleIds(List.of());
            return filter;
        }

        List<Long> roleIds = enabledRoleIds(user.getUserId());
        filter.setRoleIds(roleIds);

        Set<Long> deptIds = new LinkedHashSet<>();
        boolean allDepts = false;
        boolean selfOnly = false;
        for (Long roleId : roleIds) {
            SysRole role = sysRoleMapper.selectById(roleId);
            if (role == null || role.getDataScope() == null) {
                continue;
            }
            int scope = role.getDataScope();
            if (scope == DATA_SCOPE_ALL) {
                allDepts = true;
                break;
            }
            if (scope == DATA_SCOPE_SELF) {
                selfOnly = true;
            } else if (scope == DATA_SCOPE_DEPT) {
                if (user.getDeptId() != null) {
                    deptIds.add(user.getDeptId());
                }
            } else if (scope == DATA_SCOPE_DEPT_AND_CHILDREN) {
                deptIds.addAll(deptSubtree(user.getDeptId()));
            } else if (scope == DATA_SCOPE_CUSTOM_DEPT) {
                deptIds.addAll(customDeptScope(roleId));
            }
        }
        if (roleIds.isEmpty()) {
            // 没有任何启用角色：只看得见自己负责或自己建的文档，不至于把整库摊开
            selfOnly = true;
        }
        filter.setAllDepts(allDepts);
        // 有一个角色给到"全部数据"就不必再按部门限制；"本人数据"与部门范围同时存在时按并集处理
        filter.setSelfOnly(!allDepts && selfOnly && deptIds.isEmpty());
        filter.setDeptIds(new ArrayList<>(deptIds));
        return filter;
    }

    /**
     * 某份文档上当前用户能做哪些动作。
     *
     * <p>供详情接口返回给前端控制按钮显隐；每个写接口在服务端还会再调用
     * {@link #requireAction} 校验一次，不依赖前端是否隐藏了按钮。
     */
    public DocumentAccessVo resolveActions(DocDocument doc, LoginUser user) {
        DocumentAccessVo vo = new DocumentAccessVo();
        DocumentAccessFilter filter = buildFilter(user);
        if (!inDataScope(doc, filter)) {
            return allDenied(vo);
        }
        if (filter.isAdmin()) {
            allAllowed(vo, doc);
            applyReadOnlyStatus(vo, doc);
            return vo;
        }

        boolean publicPolicy = Objects.equals(doc.getAccessPolicy(), AccessPolicy.PUBLIC);
        boolean canView = publicPolicy;
        boolean canDownload = publicPolicy;
        boolean canPreview = publicPolicy;
        boolean canUploadVersion = false;
        boolean canEditMeta = false;
        boolean canPublish = false;
        boolean canApprove = false;
        boolean canVoid = false;
        for (DocPermissionRule rule : effectiveRules(doc)) {
            if (!grantedTo(rule, filter)) {
                continue;
            }
            canView = canView || isYes(rule.getCanView());
            canDownload = canDownload || isYes(rule.getCanDownload());
            canPreview = canPreview || isYes(rule.getCanView());
            canUploadVersion = canUploadVersion || isYes(rule.getCanUploadVersion());
            canEditMeta = canEditMeta || isYes(rule.getCanEditMeta());
            canPublish = canPublish || isYes(rule.getCanPublish());
            canApprove = canApprove || isYes(rule.getCanApprove());
            canVoid = canVoid || isYes(rule.getCanVoid());
        }

        vo.setCanView(canView);
        vo.setCanPreview(canPreview && canView);
        vo.setCanDownload(canDownload && canView);
        vo.setCanUploadVersion(canUploadVersion && canView);
        vo.setCanEditMeta(canEditMeta && canView);
        vo.setCanPublish(canPublish && canView);
        vo.setCanApprove(canApprove && canView);
        vo.setCanVoid(canVoid && canView);
        vo.setCanDelete(canView && canVoid && Objects.equals(doc.getStatus(), DocStatus.DRAFT));
        applyReadOnlyStatus(vo, doc);
        return vo;
    }

    /** 已作废或归档文档保留查看与重新启用能力，但不允许继续编辑或流转版本。 */
    private void applyReadOnlyStatus(DocumentAccessVo vo, DocDocument doc) {
        if (Objects.equals(doc.getStatus(), DocStatus.VOIDED)
                || Objects.equals(doc.getStatus(), DocStatus.ARCHIVED)) {
            vo.setCanUploadVersion(false);
            vo.setCanEditMeta(false);
            vo.setCanPublish(false);
            vo.setCanApprove(false);
            vo.setCanDelete(false);
        }
    }

    /** 数据范围内才谈得上可见；超管不受限 */
    public boolean inDataScope(DocDocument doc, DocumentAccessFilter filter) {
        if (filter.isAdmin() || filter.isAllDepts()) {
            return true;
        }
        if (filter.isSelfOnly() && !filter.getDeptIds().isEmpty()) {
            // 本人数据 + 部门范围同时存在：满足其一即可
            boolean self = Objects.equals(doc.getOwnerUserId(), filter.getUserId())
                    || Objects.equals(doc.getCreatedBy(), filter.getUserId());
            return self || inDepts(doc, filter.getDeptIds());
        }
        if (filter.isSelfOnly()) {
            return Objects.equals(doc.getOwnerUserId(), filter.getUserId())
                    || Objects.equals(doc.getCreatedBy(), filter.getUserId());
        }
        return inDepts(doc, filter.getDeptIds());
    }

    private boolean inDepts(DocDocument doc, List<Long> deptIds) {
        // 未设归属部门的文档无法判断归属，只在"全部数据"范围内可见
        return doc.getDeptId() != null && deptIds.contains(doc.getDeptId());
    }

    /**
     * 某份文档上"可审核"的候选审核人（提交审核时记到审核实例上，只作摘要展示）。
     *
     * <p>规则的取法与 {@link #resolveActions} 完全一致（文档级优先、公开策略不参与判定），
     * 只是把命中"可审核"的主体按类型展开成人：用户直接取，部门取该部门下的账号，
     * 角色取绑定了该角色的账号，最后统一按"账号启用"过滤并去重。
     *
     * <p>返回空列表表示"当前没有任何规则授予审核动作"——这<strong>不影响提交</strong>：
     * 业务单照样创建，由超管（超管跳过规则）或之后被授权的人处理；页面把候选审核人显示为 {@code -}。
     * 权限判定每次都按当前规则重算，因此这里的结果只用于展示，不作为审批的依据。
     */
    public List<SysUser> resolveApproveCandidates(DocDocument doc) {
        Set<Long> userIds = new LinkedHashSet<>();
        Set<Long> deptIds = new LinkedHashSet<>();
        Set<Long> roleIds = new LinkedHashSet<>();
        for (DocPermissionRule rule : effectiveRules(doc)) {
            if (!isYes(rule.getCanApprove()) || rule.getSubjectId() == null) {
                continue;
            }
            if (Objects.equals(rule.getSubjectType(), PermissionSubjectType.USER)) {
                userIds.add(rule.getSubjectId());
            } else if (Objects.equals(rule.getSubjectType(), PermissionSubjectType.DEPT)) {
                deptIds.add(rule.getSubjectId());
            } else if (Objects.equals(rule.getSubjectType(), PermissionSubjectType.ROLE)) {
                roleIds.add(rule.getSubjectId());
            }
        }
        if (deptIds.isEmpty() && roleIds.isEmpty()) {
            return loadEnabledUsers(userIds, Set.of(), Set.of());
        }
        return loadEnabledUsers(userIds, deptIds, roleIds);
    }

    /** 按用户 / 部门 / 角色三种主体取出启用账号并去重，按 id 升序（页面上姓名顺序稳定） */
    private List<SysUser> loadEnabledUsers(Set<Long> directUserIds, Set<Long> deptIds, Set<Long> roleIds) {
        Set<Long> allUserIds = new LinkedHashSet<>(directUserIds);
        if (!deptIds.isEmpty()) {
            sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery().in(SysUser::getDeptId, deptIds))
                    .forEach(user -> allUserIds.add(user.getId()));
        }
        if (!roleIds.isEmpty()) {
            sysUserRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery().in(SysUserRole::getRoleId, roleIds))
                    .forEach(binding -> allUserIds.add(binding.getUserId()));
        }
        if (allUserIds.isEmpty()) {
            return List.of();
        }
        return sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .in(SysUser::getId, allUserIds)
                        .eq(SysUser::getStatus, EnableStatus.ENABLED))
                .stream()
                .sorted(java.util.Comparator.comparing(SysUser::getId))
                .toList();
    }

    /** 生效规则：文档级优先于分类级；公开策略下不参与判定 */
    private List<DocPermissionRule> effectiveRules(DocDocument doc) {
        List<DocPermissionRule> rules = new ArrayList<>();
        if (Objects.equals(doc.getAccessPolicy(), AccessPolicy.PUBLIC)) {
            return rules;
        }
        rules.addAll(permissionRuleMapper.selectList(Wrappers.<DocPermissionRule>lambdaQuery()
                .eq(DocPermissionRule::getTargetType, PermissionTargetType.DOCUMENT)
                .eq(DocPermissionRule::getTargetId, doc.getId())));
        if (Objects.equals(doc.getAccessPolicy(), AccessPolicy.INHERIT_CATEGORY) && doc.getCategoryId() != null) {
            rules.addAll(permissionRuleMapper.selectList(Wrappers.<DocPermissionRule>lambdaQuery()
                    .eq(DocPermissionRule::getTargetType, PermissionTargetType.CATEGORY)
                    .eq(DocPermissionRule::getTargetId, doc.getCategoryId())));
        }
        return rules;
    }

    private boolean grantedTo(DocPermissionRule rule, DocumentAccessFilter filter) {
        if (Objects.equals(rule.getSubjectType(), PermissionSubjectType.USER)) {
            return Objects.equals(rule.getSubjectId(), filter.getUserId());
        }
        if (Objects.equals(rule.getSubjectType(), PermissionSubjectType.DEPT)) {
            return filter.getDeptIds().contains(rule.getSubjectId());
        }
        if (Objects.equals(rule.getSubjectType(), PermissionSubjectType.ROLE)) {
            return filter.getRoleIds().contains(rule.getSubjectId());
        }
        return false;
    }

    private List<Long> enabledRoleIds(Long userId) {
        List<SysUserRole> bindings = sysUserRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery()
                .eq(SysUserRole::getUserId, userId));
        List<Long> roleIds = new ArrayList<>();
        for (SysUserRole binding : bindings) {
            SysRole role = sysRoleMapper.selectById(binding.getRoleId());
            if (role != null && Objects.equals(role.getStatus(), EnableStatus.ENABLED)) {
                roleIds.add(role.getId());
            }
        }
        return roleIds;
    }

    /** 本部门及下级：部门数量有限，取全表在内存里按 parent_id 展开，避免为一棵树写递归 SQL */
    /**
     * 某个部门及其全部下级部门的 ID 集合（含自身）。
     *
     * <p>既用于"本部门及下级"数据范围，也用于台账按部门筛选：筛选项带层级（总公司 → 各部门），
     * 文档都挂在叶子部门上，选上级部门要连带下级一起查，选「总公司」即等于查看全部。
     */
    public Set<Long> deptSubtree(Long rootDeptId) {
        Set<Long> result = new LinkedHashSet<>();
        if (rootDeptId == null) {
            return result;
        }
        List<SysDept> depts = sysDeptMapper.selectList(Wrappers.<SysDept>lambdaQuery());
        Set<Long> frontier = new HashSet<>();
        frontier.add(rootDeptId);
        result.add(rootDeptId);
        boolean progressed = true;
        while (progressed) {
            progressed = false;
            for (SysDept dept : depts) {
                if (frontier.contains(dept.getParentId()) && result.add(dept.getId())) {
                    frontier.add(dept.getId());
                    progressed = true;
                }
            }
        }
        return result;
    }

    private Set<Long> customDeptScope(Long roleId) {
        List<SysRoleDeptScope> scopes = sysRoleDeptScopeMapper.selectList(
                Wrappers.<SysRoleDeptScope>lambdaQuery().eq(SysRoleDeptScope::getRoleId, roleId));
        Set<Long> result = new LinkedHashSet<>();
        for (SysRoleDeptScope scope : scopes) {
            if (scope.getDeptId() != null) {
                result.add(scope.getDeptId());
            }
        }
        return result;
    }

    private boolean isYes(Integer flag) {
        return Objects.equals(flag, YesNo.YES);
    }

    private DocumentAccessVo allAllowed(DocumentAccessVo vo, DocDocument doc) {
        vo.setCanView(true);
        vo.setCanPreview(true);
        vo.setCanDownload(true);
        vo.setCanUploadVersion(true);
        vo.setCanEditMeta(true);
        vo.setCanPublish(true);
        vo.setCanApprove(true);
        vo.setCanVoid(true);
        vo.setCanDelete(Objects.equals(doc.getStatus(), DocStatus.DRAFT));
        return vo;
    }

    private DocumentAccessVo allDenied(DocumentAccessVo vo) {
        vo.setCanView(false);
        vo.setCanPreview(false);
        vo.setCanDownload(false);
        vo.setCanUploadVersion(false);
        vo.setCanEditMeta(false);
        vo.setCanPublish(false);
        vo.setCanApprove(false);
        vo.setCanVoid(false);
        vo.setCanDelete(false);
        return vo;
    }
}
