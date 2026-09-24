package com.twd.doccenter.module.auth.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.LoginLogService;
import com.twd.doccenter.module.auth.dto.LoginRequest;
import com.twd.doccenter.module.auth.vo.CurrentUserVo;
import com.twd.doccenter.module.auth.vo.LoginVo;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.module.system.service.MenuService;
import com.twd.doccenter.module.system.vo.MenuTreeVo;
import com.twd.doccenter.security.JwtTokenProvider;
import com.twd.doccenter.security.LoginSessionStore;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 登录认证（需求 M01-001 / M01-003 / M01-004 / M01-005 / M01-006）。
 *
 * <p>登录校验顺序与提示口径：
 * <ol>
 *   <li>账号不存在、密码错误 → 都返回「用户名或密码错误」（与线上系统一致），
 *       但登录日志里的失败原因分别记为"账号不存在"与"密码错误"。两者分开写是为了审计可查，
 *       对调用方统一口径则是为了不让提示语变成账号探测工具；</li>
 *   <li>密码正确后再判断账号是否启用，停用时返回「账号已停用，请联系管理员」——
 *       同样避免未掌握密码的人拿到账号状态信息。</li>
 * </ol>
 *
 * <p>登录成功要写三样东西：Redis 会话（令牌 jti → 登录态用户）、{@code sys_user.last_login_time}、
 * {@code sys_login_log}。后两者是审计性写入，失败只记 WARN 不阻断登录：身份校验已经通过，
 * 不该因为一行日志写不进去把用户挡在门外。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /** {@code sys_user.is_admin}：1 是超管 0 不是 */
    private static final int ADMIN_FLAG_YES = 1;

    private static final String REASON_USERNAME_NOT_FOUND = "账号不存在";
    private static final String REASON_PASSWORD_MISMATCH = "密码错误";
    private static final String REASON_USER_DISABLED = "账号已停用";

    /** 账号不存在与密码错误共用同一提示语，口径与线上系统一致 */
    private static final String MESSAGE_LOGIN_FAILED = "用户名或密码错误";
    private static final String MESSAGE_USER_DISABLED = "账号已停用，请联系管理员";

    private final SysUserMapper sysUserMapper;
    private final MenuService menuService;
    private final LoginLogService loginLogService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final LoginSessionStore loginSessionStore;

    /** 账号密码登录 */
    public LoginVo login(LoginRequest request, HttpServletRequest httpRequest) {
        String username = request.getUsername().trim();
        SysUser user = findByUsername(username);
        if (user == null) {
            loginLogService.recordFailure(null, username, REASON_USERNAME_NOT_FOUND, httpRequest);
            throw new BizException(MESSAGE_LOGIN_FAILED);
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            loginLogService.recordFailure(user.getId(), user.getUsername(), REASON_PASSWORD_MISMATCH, httpRequest);
            throw new BizException(MESSAGE_LOGIN_FAILED);
        }
        if (!Objects.equals(user.getStatus(), EnableStatus.ENABLED)) {
            loginLogService.recordFailure(user.getId(), user.getUsername(), REASON_USER_DISABLED, httpRequest);
            throw new BizException(MESSAGE_USER_DISABLED);
        }

        LoginUser loginUser = buildLoginUser(user);
        JwtTokenProvider.IssuedToken issuedToken = jwtTokenProvider.issue(loginUser);
        loginUser.setTokenId(issuedToken.tokenId());
        loginSessionStore.save(issuedToken.tokenId(), loginUser, issuedToken.ttl());

        recordLoginSuccess(user, httpRequest);
        log.info("登录成功 userId={} username={} ip={}", user.getId(), user.getUsername(),
                httpRequest.getRemoteAddr());

        LoginVo loginVo = new LoginVo();
        loginVo.setToken(issuedToken.token());
        loginVo.setExpiresIn(issuedToken.ttl().toSeconds());
        loginVo.setUser(CurrentUserVo.from(loginUser));
        return loginVo;
    }

    /**
     * 退出登录：删掉当前会话。
     *
     * <p>令牌已过期或已失效时按退出成功处理——用户的目标（回到登录页）已经达成，
     * 这里再报错只会让前端多一次无意义的提示。
     */
    public void logout(String token) {
        if (token == null) {
            return;
        }
        try {
            JwtTokenProvider.ParsedToken parsedToken = jwtTokenProvider.parse(token);
            loginSessionStore.remove(parsedToken.tokenId());
        } catch (BizException ex) {
            log.debug("退出登录时令牌已失效：{}", ex.getMessage());
        }
    }

    /** 刷新页面后取当前登录用户（含权限标识） */
    public CurrentUserVo currentUser(LoginUser loginUser) {
        return CurrentUserVo.from(loginUser);
    }

    /** 当前登录用户的导航菜单树 */
    public List<MenuTreeVo> navigationMenus(LoginUser loginUser) {
        return menuService.buildNavigationTree(menuService.loadUserMenus(loginUser));
    }

    private SysUser findByUsername(String username) {
        return sysUserMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, username));
    }

    /** 由用户记录构建登录态：权限标识随登录一起加载，后续接口校验直接用会话里的这份 */
    private LoginUser buildLoginUser(SysUser user) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setRealName(user.getRealName());
        loginUser.setDeptId(user.getDeptId());
        loginUser.setAdmin(Objects.equals(user.getIsAdmin(), ADMIN_FLAG_YES));
        loginUser.setPermissions(menuService.extractPermissionCodes(menuService.loadUserMenus(loginUser)));
        return loginUser;
    }

    private void recordLoginSuccess(SysUser user, HttpServletRequest httpRequest) {
        try {
            SysUser update = new SysUser();
            update.setId(user.getId());
            update.setLastLoginTime(LocalDateTime.now());
            sysUserMapper.updateById(update);
        } catch (Exception ex) {
            log.warn("更新最后登录时间失败 userId={} 原因={}", user.getId(), ex.getMessage());
        }
        loginLogService.recordSuccess(user.getId(), user.getUsername(), httpRequest);
    }
}
