package com.twd.doccenter.module.auth.vo;

import lombok.Data;

/**
 * 登录成功返回：令牌 + 有效期 + 登录态用户。
 *
 * <p>权限标识随登录响应一次带回，前端据此控制页面与操作入口显隐（需求 M01-003 / M01-004），
 * 刷新页面时再用 {@code GET /api/auth/me} 取同一份数据。
 */
@Data
public class LoginVo {

    /** 访问令牌：后续请求放在 Authorization 请求头里 */
    private String token;

    /** 令牌有效期（秒） */
    private long expiresIn;

    /** 登录态用户 */
    private CurrentUserVo user;
}
