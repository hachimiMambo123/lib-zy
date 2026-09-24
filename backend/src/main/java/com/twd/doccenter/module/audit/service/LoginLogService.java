package com.twd.doccenter.module.audit.service;

import com.twd.doccenter.common.constant.LoginResult;
import com.twd.doccenter.common.web.ClientInfoUtils;
import com.twd.doccenter.module.audit.entity.SysLoginLog;
import com.twd.doccenter.module.audit.mapper.SysLoginLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 登录日志写入。
 *
 * <p>写日志失败不能影响登录本身：登录已经成功时若因为日志异常把用户挡在门外，属于本末倒置。
 * 因此这里捕获异常只记 WARN，不向上抛。
 *
 * <p>失败原因按 {@code fail_reason} 的列宽（255）截断。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginLogService {

    private static final int FAIL_REASON_MAX_LENGTH = 255;

    private final SysLoginLogMapper sysLoginLogMapper;

    /** 登录成功：记录用户、账号、IP、User-Agent */
    public void recordSuccess(Long userId, String username, HttpServletRequest request) {
        write(userId, username, LoginResult.SUCCESS, null, request);
    }

    /** 登录失败：原因必须写清楚（账号不存在 / 密码错误 / 账号停用），便于审计排查 */
    public void recordFailure(Long userId, String username, String failReason, HttpServletRequest request) {
        write(userId, username, LoginResult.FAILURE, failReason, request);
    }

    private void write(Long userId, String username, int loginResult, String failReason, HttpServletRequest request) {
        try {
            SysLoginLog loginLog = new SysLoginLog();
            loginLog.setUserId(userId);
            loginLog.setUsername(ClientInfoUtils.truncate(username, 64));
            loginLog.setIp(ClientInfoUtils.clientIp(request));
            loginLog.setUserAgent(ClientInfoUtils.userAgent(request));
            loginLog.setLoginResult(loginResult);
            loginLog.setFailReason(ClientInfoUtils.truncate(failReason, FAIL_REASON_MAX_LENGTH));
            sysLoginLogMapper.insert(loginLog);
        } catch (Exception ex) {
            log.warn("登录日志写入失败 userId={} username={} result={} 原因={}", userId, username, loginResult, ex.getMessage());
        }
    }
}
