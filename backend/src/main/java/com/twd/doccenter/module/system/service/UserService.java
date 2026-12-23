package com.twd.doccenter.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.common.tx.AfterCommit;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.system.dto.AssignRoleRequest;
import com.twd.doccenter.module.system.dto.UserCreateRequest;
import com.twd.doccenter.module.system.dto.UserQuery;
import com.twd.doccenter.module.system.dto.UserUpdateRequest;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.entity.SysRole;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.entity.SysUserRole;
import com.twd.doccenter.module.system.mapper.SysDeptMapper;
import com.twd.doccenter.module.system.mapper.SysRoleMapper;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.module.system.mapper.SysUserRoleMapper;
import com.twd.doccenter.module.system.vo.UserDetailVo;
import com.twd.doccenter.module.system.vo.UserVo;
import com.twd.doccenter.security.LoginSessionStore;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * 用户管理（需求 M03-001 ~ M03-008）。
 *
 * <p>几条对外行为口径：
 * <ul>
 *   <li><b>密码不由管理员设置</b>：新增用户与「重置密码」都使用默认密码
 *       {@value #DEFAULT_PASSWORD}，用户登录后自行到个人中心修改（与「重置为默认密码」一致）；</li>
 *   <li><b>账号一旦创建不可改</b>：登录账号是凭据标识，改了会让历史日志里的账号对不上；</li>
 *   <li><b>状态与权限变化即失效旧会话</b>：停用、重置密码、删除、改角色、改部门都会清掉该用户的
 *       Redis 会话，之后的令牌一律 401。</li>
 * </ul>
 *
 * <p>会话失效放在事务提交之后执行（{@link AfterCommit}）：业务回滚时不应该把用户踢下线。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    /** 新增用户与重置密码使用的默认密码，与 scripts/init-local-data.sql 的初始密码一致 */
    public static final String DEFAULT_PASSWORD = "123456";

    /** {@code sys_user.is_admin}：1 是超管 0 不是 */
    private static final int ADMIN_FLAG_YES = 1;

    private static final String BIZ_CREATE = "USER_INSERT";
    private static final String BIZ_UPDATE = "USER_UPDATE";
    private static final String BIZ_UPDATE_STATUS = "USER_UPDATE_STATUS";
    private static final String BIZ_RESET_PASSWORD = "USER_RESET_PASSWORD";
    private static final String BIZ_DELETE = "USER_DELETE";
    private static final String BIZ_ASSIGN_ROLE = "USER_ASSIGN_ROLE";

    private final SysUserMapper sysUserMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysDeptMapper sysDeptMapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginSessionStore loginSessionStore;
    private final OperLogService operLogService;

    /** 分页查询用户（登录账号 / 真实姓名 / 部门 / 状态） */
    public PageResult<UserVo> page(UserQuery query) {
        Page<UserVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        return PageResult.of(sysUserMapper.selectUserPage(page, query));
    }

    /** 用户详情（编辑抽屉与分配角色弹窗回显） */
    public UserDetailVo detail(Long id) {
        SysUser user = requireUser(id);
        UserDetailVo vo = new UserDetailVo();
        fillBaseFields(vo, user);
        vo.setRemark(user.getRemark());
        vo.setRoleIds(roleIdsOf(id));
        if (user.getDeptId() != null) {
            SysDept dept = sysDeptMapper.selectById(user.getDeptId());
            vo.setDeptName(dept == null ? null : dept.getDeptName());
        }
        return vo;
    }

    /** 新增用户（密码为默认密码，账号唯一） */
    @Transactional
    public Long create(UserCreateRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        String username = request.getUsername().trim();
        if (findByUsername(username) != null) {
            String message = "登录账号已存在：" + username;
            operLogService.recordFailure(OperModule.SYSTEM, BIZ_CREATE, null,
                    operator.getUserId(), operator.getRealName(), message, httpRequest);
            throw new BizException(message);
        }
        requireDeptExists(request.getDeptId());
        List<Long> roleIds = normalizeRoleIds(request.getRoleIds());

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        user.setRealName(request.getRealName().trim());
        user.setMobile(trimToNull(request.getMobile()));
        user.setEmail(trimToNull(request.getEmail()));
        requireContactUnique(user.getMobile(), user.getEmail(), null);
        user.setDeptId(request.getDeptId());
        user.setJobTitle(trimToNull(request.getJobTitle()));
        user.setStatus(statusOrDefault(request.getStatus()));
        // 超管标识只由初始化脚本或数据库维护，界面不提供入口，新建一律是普通账号
        user.setIsAdmin(0);
        user.setRemark(trimToNull(request.getRemark()));
        user.setCreatedBy(operator.getUserId());
        user.setUpdatedBy(operator.getUserId());
        sysUserMapper.insert(user);

        saveUserRoles(user.getId(), roleIds);

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_CREATE, user.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增用户成功 userId={} username={} 操作人={}", user.getId(), username, operator.getUsername());
        return user.getId();
    }

    /** 编辑用户基础信息（不含账号与密码） */
    @Transactional
    public void update(Long id, UserUpdateRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        SysUser existing = requireUser(id);
        requireDeptExists(request.getDeptId());
        List<Long> roleIds = normalizeRoleIds(request.getRoleIds());

        SysUser update = new SysUser();
        update.setId(id);
        update.setRealName(request.getRealName().trim());
        update.setMobile(trimToNull(request.getMobile()));
        update.setEmail(trimToNull(request.getEmail()));
        requireContactUnique(update.getMobile(), update.getEmail(), id);
        update.setDeptId(request.getDeptId());
        update.setJobTitle(trimToNull(request.getJobTitle()));
        update.setStatus(statusOrDefault(request.getStatus()));
        update.setRemark(trimToNull(request.getRemark()));
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = sysUserMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        saveUserRoles(id, roleIds);

        /*
          会话里缓存着部门与权限标识，这两样变了就必须重新登录后才算数。
          但"只改了备注、岗位、手机号"不该把正在使用系统的人踢下线——编辑自己的资料时
          尤其明显（改个手机号就提示登录已失效）。因此按实际变化分三档：
            1. 部门 / 状态 / 角色变了 → 该用户全部会话失效，重新登录后按最新权限加载；
            2. 只改了姓名 → 就地刷新会话里的姓名（顶部用户区展示的就是它），不踢人；
            3. 其余字段（手机号、邮箱、岗位、备注）→ 会话里没有它们，什么都不用做。
        */
        boolean deptChanged = !Objects.equals(existing.getDeptId(), update.getDeptId());
        boolean statusChanged = !Objects.equals(existing.getStatus(), update.getStatus());
        boolean rolesChanged = !new LinkedHashSet<>(roleIdsOf(id)).equals(new LinkedHashSet<>(roleIds));
        if (deptChanged || statusChanged || rolesChanged) {
            invalidateSessions(id);
        } else if (!Objects.equals(existing.getRealName(), update.getRealName())) {
            AfterCommit.run(() -> loginSessionStore.refreshUserNameByUser(id, update.getRealName()));
        }

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_UPDATE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);

        boolean wasEnabled = Objects.equals(existing.getStatus(), EnableStatus.ENABLED);
        boolean nowEnabled = Objects.equals(update.getStatus(), EnableStatus.ENABLED);
        if (wasEnabled && !nowEnabled) {
            log.info("用户被停用 userId={} 操作人={}", id, operator.getUsername());
        }
    }

    /** 启用 / 停用账号（停用后不能登录，旧会话立即失效） */
    @Transactional
    public void updateStatus(Long id, Integer status, LoginUser operator, HttpServletRequest httpRequest) {
        SysUser user = requireUser(id);
        if (Objects.equals(user.getStatus(), status)) {
            // 状态没变就不写库、不留日志：避免同一状态反复点击刷出一堆无意义的操作日志
            log.debug("用户状态未变化，跳过 userId={} status={}", id, status);
            return;
        }
        if (Objects.equals(id, operator.getUserId())) {
            throw new BizException("不能停用当前登录账号");
        }
        requireNotAdminAccount(user, "停用");

        SysUser update = new SysUser();
        update.setId(id);
        update.setStatus(status);
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = sysUserMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE_STATUS, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        if (Objects.equals(status, EnableStatus.DISABLED)) {
            invalidateSessions(id);
        }
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_UPDATE_STATUS, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("用户状态变更 userId={} status={} 操作人={}", id, status, operator.getUsername());
    }

    /** 重置密码为默认密码，并让该用户全部会话失效 */
    @Transactional
    public void resetPassword(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        SysUser user = requireUser(id);
        if (Objects.equals(id, operator.getUserId())) {
            throw new BizException("重置密码会退出当前登录，请改用个人中心修改密码");
        }

        SysUser update = new SysUser();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = sysUserMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_RESET_PASSWORD, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        invalidateSessions(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_RESET_PASSWORD, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("重置用户密码 userId={} username={} 操作人={}", id, user.getUsername(), operator.getUsername());
    }

    /**
     * 删除用户（需求 M03-008）。
     *
     * <p>删除前先确认没有业务引用：部门负责人、文档负责人、审批发起人 / 审核人。
     * 登录与操作日志不参与判断——审计记录本身要保留，账号删掉后日志里的 user_id 指向已删除用户是有意为之
     * （日志里同时存了账号与姓名快照，仍可追溯）。
     */
    @Transactional
    public void delete(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        SysUser user = requireUser(id);
        if (Objects.equals(id, operator.getUserId())) {
            throw new BizException("不能删除当前登录账号");
        }
        requireNotAdminAccount(user, "删除");

        List<String> references = sysUserMapper.selectUserReferences(id);
        if (!references.isEmpty()) {
            String message = "该用户仍被业务数据引用，不能删除：" + String.join("、", references);
            fail(BIZ_DELETE, id, operator, message, httpRequest);
        }

        sysUserMapper.deleteById(id);
        sysUserRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, id));

        invalidateSessions(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_DELETE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除用户 userId={} username={} 操作人={}", id, user.getUsername(), operator.getUsername());
    }

    /** 分配角色（整表覆盖；角色ID必须存在且启用） */
    @Transactional
    public void assignRoles(Long id, AssignRoleRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        requireUser(id);
        List<Long> roleIds = normalizeRoleIds(request.getRoleIds());
        saveUserRoles(id, roleIds);

        invalidateSessions(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_ASSIGN_ROLE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("分配用户角色 userId={} roleIds={} 操作人={}", id, roleIds, operator.getUsername());
    }

    /** 用户已分配的角色ID集合（「分配角色」弹窗回显选中项） */
    public List<Long> roleList(Long userId) {
        requireUser(userId);
        return roleIdsOf(userId);
    }

    private SysUser requireUser(Long id) {
        SysUser user = id == null ? null : sysUserMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在或已被删除，请刷新后重试");
        }
        return user;
    }

    /** 超管账号不允许停用与删除：避免把系统中唯一的管理员锁在门外 */
    private void requireNotAdminAccount(SysUser user, String action) {
        if (Objects.equals(user.getIsAdmin(), ADMIN_FLAG_YES)) {
            throw new BizException("系统超管账号不允许" + action);
        }
    }

    private void requireDeptExists(Long deptId) {
        if (deptId == null) {
            return;
        }
        SysDept dept = sysDeptMapper.selectById(deptId);
        if (dept == null) {
            throw new BizException("所选部门不存在，请刷新后重试");
        }
    }

    /**
     * 校验并去重角色ID。
     *
     * <p>只接受存在且启用的角色：把已停用角色分配给用户，等于给了一份"看起来有权限、登录后什么都没有"
     * 的配置（按角色加载菜单时停用角色会被排除），不如当场拒绝。
     */
    private List<Long> normalizeRoleIds(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        List<Long> distinctIds = new ArrayList<>(new LinkedHashSet<>(roleIds));
        List<SysRole> roles = sysRoleMapper.selectBatchIds(distinctIds);
        if (roles.size() != distinctIds.size()) {
            throw new BizException("所选角色不存在，请刷新后重试");
        }
        for (SysRole role : roles) {
            if (!Objects.equals(role.getStatus(), EnableStatus.ENABLED)) {
                throw new BizException("角色「" + role.getRoleName() + "」已停用，请先启用再分配");
            }
        }
        return distinctIds;
    }

    /** 重建用户角色绑定：先删后插，唯一索引兜底并发重复插入 */
    private void saveUserRoles(Long userId, List<Long> roleIds) {
        sysUserRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, userId));
        for (Long roleId : roleIds) {
            SysUserRole userRole = new SysUserRole();
            userRole.setUserId(userId);
            userRole.setRoleId(roleId);
            sysUserRoleMapper.insert(userRole);
        }
    }

    private List<Long> roleIdsOf(Long userId) {
        return sysUserRoleMapper.selectList(Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getUserId, userId)
                        .orderByAsc(SysUserRole::getRoleId))
                .stream()
                .map(SysUserRole::getRoleId)
                .toList();
    }

    /** 状态写入前统一取值：为空按启用处理 */
    private int statusOrDefault(Integer status) {
        return status == null ? EnableStatus.ENABLED : status;
    }

    /** 清掉该用户的全部登录会话（事务提交后执行） */
    private void invalidateSessions(Long userId) {
        AfterCommit.run(() -> {
            int removed = loginSessionStore.removeAllByUser(userId);
            log.info("用户变更，已失效其登录会话 userId={} 会话数={}", userId, removed);
        });
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message, HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.SYSTEM, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    private SysUser findByUsername(String username) {
        return sysUserMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
    }

    /** 手机号和邮箱均可留空，填写时必须在用户间唯一。 */
    public void requireContactUnique(String mobile, String email, Long excludedUserId) {
        if (mobile != null && sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getMobile, mobile).ne(excludedUserId != null, SysUser::getId, excludedUserId)) > 0) {
            throw new BizException("手机号已被其他用户使用：" + mobile);
        }
        if (email != null && sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getEmail, email).ne(excludedUserId != null, SysUser::getId, excludedUserId)) > 0) {
            throw new BizException("邮箱已被其他用户使用：" + email);
        }
    }

    /** 空串按未填写处理，与个人中心同一口径 */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 列表行与详情共用的字段拷贝；密码与企微/钉钉列不参与 */
    static void fillBaseFields(UserVo vo, SysUser user) {
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setMobile(user.getMobile());
        vo.setEmail(user.getEmail());
        vo.setDeptId(user.getDeptId());
        vo.setJobTitle(user.getJobTitle());
        vo.setStatus(user.getStatus());
        vo.setIsAdmin(user.getIsAdmin());
        vo.setLastLoginTime(user.getLastLoginTime());
        vo.setCreatedAt(user.getCreatedAt());
    }
}
