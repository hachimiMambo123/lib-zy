package com.twd.doccenter.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.constant.DataScope;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.common.tx.AfterCommit;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.system.dto.AssignDeptScopeRequest;
import com.twd.doccenter.module.system.dto.AssignMenuRequest;
import com.twd.doccenter.module.system.dto.RoleQuery;
import com.twd.doccenter.module.system.dto.RoleSaveRequest;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.entity.SysMenu;
import com.twd.doccenter.module.system.entity.SysRole;
import com.twd.doccenter.module.system.entity.SysRoleDeptScope;
import com.twd.doccenter.module.system.entity.SysRoleMenu;
import com.twd.doccenter.module.system.entity.SysUserRole;
import com.twd.doccenter.module.system.mapper.SysDeptMapper;
import com.twd.doccenter.module.system.mapper.SysMenuMapper;
import com.twd.doccenter.module.system.mapper.SysRoleDeptScopeMapper;
import com.twd.doccenter.module.system.mapper.SysRoleMapper;
import com.twd.doccenter.module.system.mapper.SysRoleMenuMapper;
import com.twd.doccenter.module.system.mapper.SysUserRoleMapper;
import com.twd.doccenter.module.system.vo.RoleVo;
import com.twd.doccenter.security.LoginSessionStore;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * 角色管理（需求 M03-015 ~ M03-019）。
 *
 * <p>一个角色由三块配置组成，分别对应三个入口，互不覆盖：
 * <ul>
 *   <li><b>基础信息</b>（名称、编码、数据范围、状态、备注）——新增／编辑；</li>
 *   <li><b>菜单范围</b>（{@code sys_role_menu}）——「菜单」入口，决定能看见哪些页面与按钮；</li>
 *   <li><b>部门范围</b>（{@code sys_role_dept_scope}）——「部门范围」入口，只在数据范围为
 *       自定义部门时生效，决定能看哪些组织的数据。</li>
 * </ul>
 *
 * <p>角色权限、状态一变化就让该角色下所有用户的会话失效：权限明细缓存在 Redis 会话里，
 * 不失效的话用户不重新登录就一直用着旧权限（AGENTS.md 第 7 节）。
 * 失效动作放在事务提交后执行，回滚时不会误踢。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleService {

    private static final String BIZ_CREATE = "ROLE_INSERT";
    private static final String BIZ_UPDATE = "ROLE_UPDATE";
    private static final String BIZ_UPDATE_STATUS = "ROLE_UPDATE_STATUS";
    private static final String BIZ_DELETE = "ROLE_DELETE";
    private static final String BIZ_ASSIGN_MENU = "ROLE_ASSIGN_MENU";
    private static final String BIZ_ASSIGN_DEPT_SCOPE = "ROLE_ASSIGN_DEPT_SCOPE";

    private final SysRoleMapper sysRoleMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final SysRoleDeptScopeMapper sysRoleDeptScopeMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysMenuMapper sysMenuMapper;
    private final SysDeptMapper sysDeptMapper;
    private final LoginSessionStore loginSessionStore;
    private final OperLogService operLogService;

    /** 分页查询角色（角色名称 / 角色编码 / 状态） */
    public PageResult<RoleVo> page(RoleQuery query) {
        Page<SysRole> page = new Page<>(query.getPageNum(), query.getPageSize());
        Page<SysRole> result = sysRoleMapper.selectPage(page, Wrappers.<SysRole>lambdaQuery()
                .like(hasText(query.getRoleName()), SysRole::getRoleName, trim(query.getRoleName()))
                .like(hasText(query.getRoleCode()), SysRole::getRoleCode, trim(query.getRoleCode()))
                .eq(query.getStatus() != null, SysRole::getStatus, query.getStatus())
                .orderByAsc(SysRole::getId));
        List<RoleVo> records = result.getRecords().stream().map(this::toVo).toList();
        return PageResult.of(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /** 角色详情 */
    public RoleVo detail(Long id) {
        return toVo(requireRole(id));
    }

    /** 新增角色 */
    @Transactional
    public Long create(RoleSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        String roleCode = request.getRoleCode().trim();
        requireRoleCodeAvailable(roleCode, null);

        SysRole role = new SysRole();
        role.setRoleName(request.getRoleName().trim());
        role.setRoleCode(roleCode);
        role.setDataScope(request.getDataScope());
        role.setStatus(request.getStatus() == null ? EnableStatus.ENABLED : request.getStatus());
        role.setRemark(trimToNull(request.getRemark()));
        role.setCreatedBy(operator.getUserId());
        role.setUpdatedBy(operator.getUserId());
        sysRoleMapper.insert(role);

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_CREATE, role.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增角色成功 roleId={} code={} 操作人={}", role.getId(), roleCode, operator.getUsername());
        return role.getId();
    }

    /** 编辑角色基础信息 */
    @Transactional
    public void update(Long id, RoleSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        SysRole existing = requireRole(id);
        String roleCode = request.getRoleCode().trim();
        requireRoleCodeAvailable(roleCode, id);

        SysRole update = new SysRole();
        update.setId(id);
        update.setRoleName(request.getRoleName().trim());
        update.setRoleCode(roleCode);
        update.setDataScope(request.getDataScope());
        update.setStatus(request.getStatus() == null ? EnableStatus.ENABLED : request.getStatus());
        update.setRemark(trimToNull(request.getRemark()));
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = sysRoleMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        // 数据范围或启停状态变化会影响该角色下所有用户能看到的数据，让旧会话失效
        if (!Objects.equals(existing.getDataScope(), update.getDataScope())
                || !Objects.equals(existing.getStatus(), update.getStatus())) {
            invalidateRoleSessions(id);
        }
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_UPDATE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
    }

    /** 启用 / 停用角色：停用后不能再分配给新用户，其菜单也不再下发 */
    @Transactional
    public void updateStatus(Long id, Integer status, LoginUser operator, HttpServletRequest httpRequest) {
        SysRole role = requireRole(id);
        if (Objects.equals(role.getStatus(), status)) {
            log.debug("角色状态未变化，跳过 roleId={} status={}", id, status);
            return;
        }

        SysRole update = new SysRole();
        update.setId(id);
        update.setStatus(status);
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = sysRoleMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE_STATUS, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        invalidateRoleSessions(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_UPDATE_STATUS, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("角色状态变更 roleId={} status={} 操作人={}", id, status, operator.getUsername());
    }

    /** 删除角色：有用户仍绑定该角色时拒绝（需求 M03-018「删除前确认无在用依赖」） */
    @Transactional
    public void delete(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        SysRole role = requireRole(id);
        List<Long> userIds = userIdsOfRole(id);
        if (!userIds.isEmpty()) {
            String message = "该角色仍被 " + userIds.size() + " 个用户使用，请先解除分配再删除";
            fail(BIZ_DELETE, id, operator, message, httpRequest);
        }

        sysRoleMapper.deleteById(id);
        sysRoleMenuMapper.delete(Wrappers.<SysRoleMenu>lambdaQuery().eq(SysRoleMenu::getRoleId, id));
        sysRoleDeptScopeMapper.delete(Wrappers.<SysRoleDeptScope>lambdaQuery().eq(SysRoleDeptScope::getRoleId, id));

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_DELETE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除角色 roleId={} code={} 操作人={}", id, role.getRoleCode(), operator.getUsername());
    }

    /** 分配菜单范围（整表覆盖；菜单ID必须存在） */
    @Transactional
    public void assignMenus(Long id, AssignMenuRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        requireRole(id);
        List<Long> menuIds = distinctIds(request.getMenuIds());
        if (!menuIds.isEmpty()) {
            List<SysMenu> menus = sysMenuMapper.selectBatchIds(menuIds);
            if (menus.size() != menuIds.size()) {
                throw new BizException("所选菜单不存在，请刷新后重试");
            }
        }

        sysRoleMenuMapper.delete(Wrappers.<SysRoleMenu>lambdaQuery().eq(SysRoleMenu::getRoleId, id));
        for (Long menuId : menuIds) {
            SysRoleMenu roleMenu = new SysRoleMenu();
            roleMenu.setRoleId(id);
            roleMenu.setMenuId(menuId);
            sysRoleMenuMapper.insert(roleMenu);
        }

        invalidateRoleSessions(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_ASSIGN_MENU, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("分配角色菜单 roleId={} 菜单数={} 操作人={}", id, menuIds.size(), operator.getUsername());
    }

    /** 分配部门范围（整表覆盖；部门ID必须存在） */
    @Transactional
    public void assignDeptScopes(Long id, AssignDeptScopeRequest request, LoginUser operator,
                                 HttpServletRequest httpRequest) {
        SysRole role = requireRole(id);
        List<Long> deptIds = distinctIds(request.getDeptIds());
        if (!deptIds.isEmpty()) {
            List<SysDept> depts = sysDeptMapper.selectBatchIds(deptIds);
            if (depts.size() != deptIds.size()) {
                throw new BizException("所选部门不存在，请刷新后重试");
            }
        }
        // 数据范围为自定义部门时必须有部门可选，否则等于"什么数据都看不到"，属于配置错误而非正常状态
        if (Objects.equals(role.getDataScope(), DataScope.CUSTOM_DEPT) && deptIds.isEmpty()) {
            throw new BizException("数据范围为自定义部门时，至少需要选择一个部门");
        }

        sysRoleDeptScopeMapper.delete(Wrappers.<SysRoleDeptScope>lambdaQuery().eq(SysRoleDeptScope::getRoleId, id));
        for (Long deptId : deptIds) {
            SysRoleDeptScope scope = new SysRoleDeptScope();
            scope.setRoleId(id);
            scope.setDeptId(deptId);
            sysRoleDeptScopeMapper.insert(scope);
        }

        invalidateRoleSessions(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_ASSIGN_DEPT_SCOPE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("分配角色部门范围 roleId={} 部门数={} 操作人={}", id, deptIds.size(), operator.getUsername());
    }

    /** 角色已授权的菜单ID集合（「分配菜单」抽屉回显勾选状态） */
    public List<Long> menuList(Long roleId) {
        requireRole(roleId);
        return sysRoleMenuMapper.selectList(Wrappers.<SysRoleMenu>lambdaQuery()
                        .eq(SysRoleMenu::getRoleId, roleId)
                        .orderByAsc(SysRoleMenu::getMenuId))
                .stream()
                .map(SysRoleMenu::getMenuId)
                .toList();
    }

    /** 角色已授权的部门ID集合（「分配部门范围」抽屉回显勾选状态） */
    public List<Long> deptScopeList(Long roleId) {
        requireRole(roleId);
        return sysRoleDeptScopeMapper.selectList(Wrappers.<SysRoleDeptScope>lambdaQuery()
                        .eq(SysRoleDeptScope::getRoleId, roleId)
                        .orderByAsc(SysRoleDeptScope::getDeptId))
                .stream()
                .map(SysRoleDeptScope::getDeptId)
                .toList();
    }

    /** 角色下拉选项（用户管理里「分配角色」用）：只给启用角色 */
    public List<RoleVo> enabledRoles() {
        return sysRoleMapper.selectList(Wrappers.<SysRole>lambdaQuery()
                        .eq(SysRole::getStatus, EnableStatus.ENABLED)
                        .orderByAsc(SysRole::getId))
                .stream()
                .map(this::toVo)
                .toList();
    }

    private SysRole requireRole(Long id) {
        SysRole role = id == null ? null : sysRoleMapper.selectById(id);
        if (role == null) {
            throw new BizException("角色不存在或已被删除，请刷新后重试");
        }
        return role;
    }

    private void requireRoleCodeAvailable(String roleCode, Long excludeId) {
        Long count = sysRoleMapper.selectCount(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getRoleCode, roleCode)
                .ne(excludeId != null, SysRole::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException("角色编码已存在：" + roleCode);
        }
    }

    /** 绑定该角色的用户ID集合 */
    private List<Long> userIdsOfRole(Long roleId) {
        return sysUserRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getRoleId, roleId))
                .stream()
                .map(SysUserRole::getUserId)
                .toList();
    }

    /** 让该角色下所有用户重新登录（事务提交后执行） */
    private void invalidateRoleSessions(Long roleId) {
        List<Long> userIds = userIdsOfRole(roleId);
        if (userIds.isEmpty()) {
            return;
        }
        AfterCommit.run(() -> {
            int removed = 0;
            for (Long userId : userIds) {
                removed += loginSessionStore.removeAllByUser(userId);
            }
            log.info("角色权限变更，已失效相关用户会话 roleId={} 用户数={} 会话数={}", roleId, userIds.size(), removed);
        });
    }

    private List<Long> distinctIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }

    private RoleVo toVo(SysRole role) {
        RoleVo vo = new RoleVo();
        vo.setId(role.getId());
        vo.setRoleName(role.getRoleName());
        vo.setRoleCode(role.getRoleCode());
        vo.setDataScope(role.getDataScope());
        vo.setStatus(role.getStatus());
        vo.setRemark(role.getRemark());
        vo.setCreatedAt(role.getCreatedAt());
        return vo;
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message, HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.SYSTEM, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
