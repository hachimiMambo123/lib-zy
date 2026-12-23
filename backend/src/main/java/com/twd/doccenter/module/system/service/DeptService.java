package com.twd.doccenter.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.common.tx.AfterCommit;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.system.dto.DeptSaveRequest;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.entity.SysRole;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.entity.SysUserRole;
import com.twd.doccenter.module.system.mapper.SysDeptMapper;
import com.twd.doccenter.module.system.mapper.SysRoleMapper;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.module.system.mapper.SysUserRoleMapper;
import com.twd.doccenter.security.LoginSessionStore;
import com.twd.doccenter.module.system.vo.DeptDetailVo;
import com.twd.doccenter.module.system.vo.DeptTreeVo;
import com.twd.doccenter.module.system.vo.DeptUserCountVo;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 部门管理（需求 M03-009 ~ M03-012）。
 *
 * <p>结构上是一棵树（{@code parent_id} 自关联，0 为根）。几条对外行为口径：
 * <ul>
 *   <li><b>要能被改回来</b>：部门树包含停用部门（否则停用后就点不开、改不回来），停用只做状态标记；</li>
 *   <li><b>不允许成环</b>：上级部门不能选自己或自己的下级，否则树会断成不可达的环；</li>
 *   <li><b>停用不级联</b>：停用部门不会停用下级，也不会把用户迁走——部门层级影响用户归属、
 *       文档归属与数据范围，静默级联的后果比"多一次手工确认"大得多（需求 M03-012 的业务规则）；</li>
 *   <li><b>删除有条件</b>：存在下级部门、关联用户、文档归属或角色数据范围引用时拒绝删除，
 *       并说明被谁引用（需求 M03-012）。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeptService {

    /** {@code sys_dept.parent_id} 的根节点取值 */
    private static final long ROOT_PARENT_ID = 0L;
    private static final String DEPT_ADMIN_ROLE_CODE = "DEPT_ADMIN";

    private static final String BIZ_CREATE = "DEPT_INSERT";
    private static final String BIZ_UPDATE = "DEPT_UPDATE";
    private static final String BIZ_UPDATE_STATUS = "DEPT_UPDATE_STATUS";
    private static final String BIZ_DELETE = "DEPT_DELETE";

    private final SysDeptMapper sysDeptMapper;
    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final LoginSessionStore loginSessionStore;
    private final OperLogService operLogService;

    /** 部门树（含停用部门，按排序号与ID排列） */
    public List<DeptTreeVo> tree() {
        List<SysDept> depts = sysDeptMapper.selectList(Wrappers.<SysDept>lambdaQuery()
                .orderByAsc(SysDept::getSortNo)
                .orderByAsc(SysDept::getId));
        Map<Long, String> leaderNames = leaderNames(depts);
        Map<Long, Long> userCounts = new LinkedHashMap<>();
        for (DeptUserCountVo count : sysDeptMapper.selectUserCountsByDept()) {
            userCounts.put(count.getDeptId(), count.getUserCount());
        }

        Map<Long, DeptTreeVo> nodeMap = new LinkedHashMap<>();
        for (SysDept dept : depts) {
            DeptTreeVo node = toTreeVo(dept, leaderNames);
            node.setUserCount(userCounts.getOrDefault(dept.getId(), 0L));
            nodeMap.put(dept.getId(), node);
        }

        List<DeptTreeVo> roots = new ArrayList<>();
        for (DeptTreeVo node : nodeMap.values()) {
            DeptTreeVo parent = node.getParentId() == null ? null : nodeMap.get(node.getParentId());
            if (parent == null) {
                // 父节点缺失（数据被手工改过）时按根节点挂出，不静默丢弃
                roots.add(node);
                continue;
            }
            if (parent.getChildren() == null) {
                parent.setChildren(new ArrayList<>());
            }
            parent.getChildren().add(node);
        }
        roots.forEach(this::setSubtreeUserCount);
        return roots;
    }

    /** 上级部门人数包含自身及全部下级部门的用户数 */
    private long setSubtreeUserCount(DeptTreeVo node) {
        long userCount = node.getUserCount() == null ? 0L : node.getUserCount();
        if (node.getChildren() != null) {
            for (DeptTreeVo child : node.getChildren()) {
                userCount += setSubtreeUserCount(child);
            }
        }
        node.setUserCount(userCount);
        return userCount;
    }

    /** 部门详情（右侧信息区） */
    public DeptDetailVo detail(Long id) {
        SysDept dept = requireDept(id);
        DeptDetailVo vo = new DeptDetailVo();
        vo.setId(dept.getId());
        vo.setParentId(dept.getParentId());
        if (dept.getParentId() != null && dept.getParentId() != ROOT_PARENT_ID) {
            SysDept parent = sysDeptMapper.selectById(dept.getParentId());
            vo.setParentName(parent == null ? null : parent.getDeptName());
        }
        vo.setDeptName(dept.getDeptName());
        vo.setDeptCode(dept.getDeptCode());
        vo.setLeaderUserId(dept.getLeaderUserId());
        vo.setLeaderName(leaderDisplay(dept.getLeaderUserId()));
        vo.setSortNo(dept.getSortNo());
        vo.setStatus(dept.getStatus());
        vo.setRemark(dept.getRemark());
        vo.setUpdatedAt(dept.getUpdatedAt());
        return vo;
    }

    /** 新增部门（顶级、同级或下级，由 parentId 决定） */
    @Transactional
    public Long create(DeptSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        Long parentId = normalizeParentId(request.getParentId());
        requireParentExists(parentId);
        String deptCode = trimToNull(request.getDeptCode());
        requireDeptCodeAvailable(deptCode, null);

        SysDept dept = new SysDept();
        dept.setParentId(parentId);
        dept.setDeptName(request.getDeptName().trim());
        dept.setDeptCode(deptCode);
        dept.setLeaderUserId(requireLeaderExists(request.getLeaderUserId()));
        dept.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        dept.setStatus(request.getStatus() == null ? EnableStatus.ENABLED : request.getStatus());
        dept.setRemark(trimToNull(request.getRemark()));
        dept.setCreatedBy(operator.getUserId());
        dept.setUpdatedBy(operator.getUserId());
        sysDeptMapper.insert(dept);
        assignDeptAdminRole(dept.getLeaderUserId());

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_CREATE, dept.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增部门成功 deptId={} name={} 操作人={}", dept.getId(), dept.getDeptName(), operator.getUsername());
        return dept.getId();
    }

    /** 编辑部门（名称、编码、负责人、排序、状态、备注，可调整上级部门） */
    @Transactional
    public void update(Long id, DeptSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        requireDept(id);
        Long parentId = normalizeParentId(request.getParentId());
        requireParentExists(parentId);
        requireNotSelfOrDescendant(id, parentId);
        String deptCode = trimToNull(request.getDeptCode());
        requireDeptCodeAvailable(deptCode, id);

        SysDept update = new SysDept();
        update.setId(id);
        update.setParentId(parentId);
        update.setDeptName(request.getDeptName().trim());
        update.setDeptCode(deptCode);
        update.setLeaderUserId(requireLeaderExists(request.getLeaderUserId()));
        update.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        update.setStatus(request.getStatus() == null ? EnableStatus.ENABLED : request.getStatus());
        update.setRemark(trimToNull(request.getRemark()));
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = sysDeptMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }
        assignDeptAdminRole(update.getLeaderUserId());

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_UPDATE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
    }

    /** 启用 / 停用部门：只改状态，不级联下级，也不调整用户归属 */
    @Transactional
    public void updateStatus(Long id, Integer status, LoginUser operator, HttpServletRequest httpRequest) {
        SysDept dept = requireDept(id);
        if (Objects.equals(dept.getStatus(), status)) {
            log.debug("部门状态未变化，跳过 deptId={} status={}", id, status);
            return;
        }

        SysDept update = new SysDept();
        update.setId(id);
        update.setStatus(status);
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = sysDeptMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE_STATUS, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_UPDATE_STATUS, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("部门状态变更 deptId={} status={} 操作人={}", id, status, operator.getUsername());
    }

    /** 删除部门：有下级、有用户、有文档归属或被角色数据范围引用时拒绝 */
    @Transactional
    public void delete(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        SysDept dept = requireDept(id);
        List<String> references = sysDeptMapper.selectDeptReferences(id);
        if (!references.isEmpty()) {
            String message = "该部门仍被以下数据引用，不能删除：" + String.join("、", references);
            fail(BIZ_DELETE, id, operator, message, httpRequest);
        }

        sysDeptMapper.deleteById(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_DELETE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除部门 deptId={} name={} 操作人={}", id, dept.getDeptName(), operator.getUsername());
    }

    /** 部门ID与名称映射，供用户管理等模块做下拉与名称回显 */
    public Map<Long, String> deptNameMap() {
        Map<Long, String> names = new LinkedHashMap<>();
        for (SysDept dept : sysDeptMapper.selectList(Wrappers.<SysDept>lambdaQuery()
                .orderByAsc(SysDept::getSortNo)
                .orderByAsc(SysDept::getId))) {
            names.put(dept.getId(), dept.getDeptName());
        }
        return names;
    }

    private SysDept requireDept(Long id) {
        SysDept dept = id == null ? null : sysDeptMapper.selectById(id);
        if (dept == null) {
            throw new BizException("部门不存在或已被删除，请刷新后重试");
        }
        return dept;
    }

    private Long normalizeParentId(Long parentId) {
        return parentId == null ? ROOT_PARENT_ID : parentId;
    }

    private void requireParentExists(Long parentId) {
        if (parentId == ROOT_PARENT_ID) {
            return;
        }
        if (sysDeptMapper.selectById(parentId) == null) {
            throw new BizException("上级部门不存在，请刷新后重试");
        }
    }

    /** 上级部门不能是自己或自己的下级：否则树里出现环，相关节点再也无法从根访问 */
    private void requireNotSelfOrDescendant(Long deptId, Long parentId) {
        if (Objects.equals(deptId, parentId)) {
            throw new BizException("上级部门不能是自己");
        }
        if (parentId == ROOT_PARENT_ID) {
            return;
        }
        if (descendantIds(deptId).contains(parentId)) {
            throw new BizException("上级部门不能是自己的下级部门");
        }
    }

    /** 下级部门ID集合（含全部层级），用一次全量查询在内存里展开 */
    private List<Long> descendantIds(Long deptId) {
        List<SysDept> all = sysDeptMapper.selectList(null);
        Map<Long, List<Long>> childrenByParent = new LinkedHashMap<>();
        for (SysDept dept : all) {
            childrenByParent.computeIfAbsent(dept.getParentId(), key -> new ArrayList<>()).add(dept.getId());
        }
        List<Long> result = new ArrayList<>();
        List<Long> pending = new ArrayList<>(childrenByParent.getOrDefault(deptId, List.of()));
        while (!pending.isEmpty()) {
            Long current = pending.remove(0);
            result.add(current);
            pending.addAll(childrenByParent.getOrDefault(current, List.of()));
        }
        return result;
    }

    /** 部门编码全局唯一；留空表示不填，多条空值不冲突（数据库唯一索引允许多个 NULL） */
    private void requireDeptCodeAvailable(String deptCode, Long excludeId) {
        if (deptCode == null) {
            return;
        }
        Long count = sysDeptMapper.selectCount(Wrappers.<SysDept>lambdaQuery()
                .eq(SysDept::getDeptCode, deptCode)
                .ne(excludeId != null, SysDept::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException("部门编码已存在：" + deptCode);
        }
    }

    private Long requireLeaderExists(Long leaderUserId) {
        if (leaderUserId == null) {
            return null;
        }
        if (sysUserMapper.selectById(leaderUserId) == null) {
            throw new BizException("所选负责人不存在，请刷新后重试");
        }
        return leaderUserId;
    }

    /** 部门负责人必须具备部门管理员角色；保留用户已有的其它角色，重复保存保持幂等。 */
    private void assignDeptAdminRole(Long leaderUserId) {
        if (leaderUserId == null) {
            return;
        }
        SysRole role = sysRoleMapper.selectOne(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getRoleCode, DEPT_ADMIN_ROLE_CODE)
                .eq(SysRole::getStatus, EnableStatus.ENABLED)
                .last("LIMIT 1"));
        if (role == null) {
            throw new BizException("部门管理员角色不存在或已停用，请先启用该角色");
        }
        Long bindingCount = sysUserRoleMapper.selectCount(Wrappers.<SysUserRole>lambdaQuery()
                .eq(SysUserRole::getUserId, leaderUserId)
                .eq(SysUserRole::getRoleId, role.getId()));
        if (bindingCount != null && bindingCount > 0) {
            return;
        }
        SysUserRole binding = new SysUserRole();
        binding.setUserId(leaderUserId);
        binding.setRoleId(role.getId());
        sysUserRoleMapper.insert(binding);
        AfterCommit.run(() -> loginSessionStore.removeAllByUser(leaderUserId));
    }

    /** 负责人展示为「姓名 / 账号」，与部门信息区一致 */
    private String leaderDisplay(Long leaderUserId) {
        if (leaderUserId == null) {
            return null;
        }
        SysUser user = sysUserMapper.selectById(leaderUserId);
        return user == null ? null : user.getRealName() + " / " + user.getUsername();
    }

    private Map<Long, String> leaderNames(List<SysDept> depts) {
        List<Long> leaderIds = depts.stream()
                .map(SysDept::getLeaderUserId)
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
        if (leaderIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> names = new LinkedHashMap<>();
        for (SysUser user : sysUserMapper.selectBatchIds(leaderIds)) {
            names.put(user.getId(), user.getRealName());
        }
        return names;
    }

    private DeptTreeVo toTreeVo(SysDept dept, Map<Long, String> leaderNames) {
        DeptTreeVo vo = new DeptTreeVo();
        vo.setId(dept.getId());
        vo.setParentId(dept.getParentId());
        vo.setDeptName(dept.getDeptName());
        vo.setDeptCode(dept.getDeptCode());
        vo.setLeaderUserId(dept.getLeaderUserId());
        // Map.of() 不接受 null 键，未指定负责人时直接给 null，避免在遍历里抛 NPE
        vo.setLeaderName(dept.getLeaderUserId() == null ? null : leaderNames.get(dept.getLeaderUserId()));
        vo.setSortNo(dept.getSortNo());
        vo.setStatus(dept.getStatus());
        return vo;
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message, HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.SYSTEM, bizType, bizId,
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
