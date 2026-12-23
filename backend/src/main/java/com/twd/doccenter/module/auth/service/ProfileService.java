package com.twd.doccenter.module.auth.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.auth.dto.ChangePasswordRequest;
import com.twd.doccenter.module.auth.dto.UpdateProfileRequest;
import com.twd.doccenter.module.auth.vo.ProfileVo;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.security.LoginSessionStore;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 个人中心（需求 M01-007）：查看与维护本人资料、修改本人密码。
 *
 * <p>三项操作都只作用于"当前登录用户"，用户 ID 一律由登录态传入，不接受前端指定，
 * 从接口层面排除越权改他人资料的可能。
 *
 * <p>事务说明：这里的业务写入都是 {@code sys_user} 单行更新，本身就是原子的；
 * 审计日志按"失败不影响业务"的口径单独写入（见 {@link OperLogService}），
 * 因此没有开事务——把两者放进一个事务反而会造成"日志写不进去就回滚业务数据"。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProfileService {

    private static final int MAX_PASSWORD_LENGTH_AFTER_ENCODE = 255;

    private static final String MODULE_AUTH = "AUTH";
    private static final String BIZ_UPDATE_PROFILE = "UPDATE_PROFILE";
    private static final String BIZ_CHANGE_PASSWORD = "CHANGE_PASSWORD";

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginSessionStore loginSessionStore;
    private final OperLogService operLogService;

    /** 查看本人资料 */
    public ProfileVo getProfile(Long userId) {
        return toVo(requireUser(userId));
    }

    /**
     * 维护本人资料（姓名、手机号、邮箱、岗位）。
     *
     * <p>改完同步刷新 Redis 会话里的姓名：顶部用户区取自会话，不刷新的话要等重新登录才会变。
     */
    public ProfileVo updateProfile(LoginUser loginUser, UpdateProfileRequest request, HttpServletRequest httpRequest) {
        SysUser user = requireUser(loginUser.getUserId());

        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setRealName(request.getRealName().trim());
        update.setMobile(trimToNull(request.getMobile()));
        update.setEmail(trimToNull(request.getEmail()));
        if (update.getMobile() != null && sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getMobile, update.getMobile()).ne(SysUser::getId, user.getId())) > 0) {
            throw new BizException("手机号已被其他用户使用：" + update.getMobile());
        }
        if (update.getEmail() != null && sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getEmail, update.getEmail()).ne(SysUser::getId, user.getId())) > 0) {
            throw new BizException("邮箱已被其他用户使用：" + update.getEmail());
        }
        update.setJobTitle(trimToNull(request.getJobTitle()));
        int affectedRows = sysUserMapper.updateById(update);
        if (affectedRows != 1) {
            operLogService.recordFailure(MODULE_AUTH, BIZ_UPDATE_PROFILE, loginUser.getUserId(),
                    loginUser.getUserId(), loginUser.getRealName(), "资料更新影响行数异常：" + affectedRows, httpRequest);
            throw new BizException("资料保存失败，请刷新后重试");
        }

        if (loginUser.getTokenId() != null) {
            loginUser.setRealName(update.getRealName());
            loginSessionStore.refreshUser(loginUser.getTokenId(), loginUser);
        }
        operLogService.recordSuccess(MODULE_AUTH, BIZ_UPDATE_PROFILE, loginUser.getUserId(),
                loginUser.getUserId(), loginUser.getRealName(), httpRequest);

        user.setRealName(update.getRealName());
        user.setMobile(update.getMobile());
        user.setEmail(update.getEmail());
        user.setJobTitle(update.getJobTitle());
        return toVo(user);
    }

    /**
     * 修改本人密码。
     *
     * <p>校验三件事：旧密码必须正确、新密码不能与旧密码相同、两次输入的新密码必须一致。
     *
     * <p>修改成功后按用户维度清空全部会话（含当前会话），前端收到成功后跳登录页重新登录。
     * 这样"改密码"与"重置密码"的语义一致：密码一旦变化，所有持有旧凭据的会话立即失效，
     * 不需要逐个判断哪个是本人当前窗口。
     */
    public void changePassword(LoginUser loginUser, ChangePasswordRequest request, HttpServletRequest httpRequest) {
        SysUser user = requireUser(loginUser.getUserId());

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            operLogService.recordFailure(MODULE_AUTH, BIZ_CHANGE_PASSWORD, user.getId(),
                    loginUser.getUserId(), loginUser.getRealName(), "旧密码不正确", httpRequest);
            throw new BizException("旧密码不正确");
        }
        if (!Objects.equals(request.getNewPassword(), request.getConfirmPassword())) {
            throw new BizException("两次输入的新密码不一致");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            // 与旧密码相同属于凭据相关失败，和"旧密码不正确"一样留痕，便于审计异常的改密尝试
            operLogService.recordFailure(MODULE_AUTH, BIZ_CHANGE_PASSWORD, user.getId(),
                    loginUser.getUserId(), loginUser.getRealName(), "新密码与旧密码相同", httpRequest);
            throw new BizException("新密码不能与旧密码相同");
        }

        String encodedPassword = passwordEncoder.encode(request.getNewPassword());
        if (encodedPassword == null || encodedPassword.length() > MAX_PASSWORD_LENGTH_AFTER_ENCODE) {
            throw new BizException("新密码不符合要求，请更换后重试");
        }

        SysUser update = new SysUser();
        update.setId(user.getId());
        update.setPassword(encodedPassword);
        int affectedRows = sysUserMapper.updateById(update);
        if (affectedRows != 1) {
            operLogService.recordFailure(MODULE_AUTH, BIZ_CHANGE_PASSWORD, user.getId(),
                    loginUser.getUserId(), loginUser.getRealName(), "密码更新影响行数异常：" + affectedRows, httpRequest);
            throw new BizException("密码修改失败，请刷新后重试");
        }

        int removedSessions = loginSessionStore.removeAllByUser(user.getId());
        log.info("密码修改成功，已失效该用户全部会话 userId={} 会话数={}", user.getId(), removedSessions);
        operLogService.recordSuccess(MODULE_AUTH, BIZ_CHANGE_PASSWORD, user.getId(),
                loginUser.getUserId(), loginUser.getRealName(), httpRequest);
    }

    private SysUser requireUser(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BizException("用户不存在或已被删除，请重新登录");
        }
        return user;
    }

    private ProfileVo toVo(SysUser user) {
        ProfileVo vo = new ProfileVo();
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setMobile(user.getMobile());
        vo.setEmail(user.getEmail());
        vo.setJobTitle(user.getJobTitle());
        return vo;
    }

    /** 空串按未填写处理：清空手机号、邮箱时前端提交的就是空串，存 null 比存空串更好判断 */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
