package com.twd.doccenter.security;

import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.common.exception.BizException;

/**
 * 当前请求的登录用户，由 {@link JwtAuthInterceptor} 在进入 controller 前写入、请求结束时清理。
 *
 * <p>注意：这是 ThreadLocal 实现，只对当前请求线程有效。异步线程、线程池任务里取不到，
 * 需要把用户信息显式传过去。
 */
public final class LoginUserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private LoginUserContext() {
    }

    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 取当前登录用户，取不到按未登录处理 */
    public static LoginUser require() {
        LoginUser loginUser = HOLDER.get();
        if (loginUser == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return loginUser;
    }

    public static Long requireUserId() {
        return require().getUserId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
