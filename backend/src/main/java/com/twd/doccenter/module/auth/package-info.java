/**
 * 一、登录认证与个人中心：账号密码登录、密码显隐、登录会话与权限加载、退出登录、个人中心。
 *
 * <p>相关表：{@code sys_user}、{@code sys_user_role}、{@code sys_login_log}。
 *
 * <p>实现要点：登录成功/失败都要写登录日志；账号停用、重置密码、角色权限调整后要删除
 * Redis 会话使旧令牌立即失效（{@link com.twd.doccenter.security.LoginSessionStore}）。
 * 登录接口属于免登录接口，实现后需加入 {@code app.security.permit-urls} 放行清单。
 */
package com.twd.doccenter.module.auth;
