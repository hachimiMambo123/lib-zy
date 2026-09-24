package com.twd.doccenter.common.constant;

/**
 * 登录结果字典：{@code sys_login_log.login_result}（AGENTS.md 第 6 节）。
 *
 * <p>成功与失败都要留痕，失败时把原因写进 {@code fail_reason}，便于「八、日志审计」
 * 的登录日志页排查异常登录。
 */
public final class LoginResult {

    /** 登录成功 */
    public static final int SUCCESS = 1;

    /** 登录失败 */
    public static final int FAILURE = 0;

    private LoginResult() {
    }
}
