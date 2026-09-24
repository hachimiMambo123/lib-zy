/**
 * 三、系统管理：用户、部门、菜单、角色与数据范围、系统配置。
 *
 * <p>相关表：{@code sys_user}、{@code sys_dept}、{@code sys_role}、{@code sys_user_role}、
 * {@code sys_role_menu}、{@code sys_role_dept_scope}、{@code sys_menu}、{@code sys_config}。
 *
 * <p>实现要点：数据范围取 {@code sys_role.data_scope}（1 本人 / 2 本部门 / 3 本部门及下级 /
 * 4 全部 / 5 自定义部门，取值为 5 时以 {@code sys_role_dept_scope} 为准）；
 * 账号停用、重置密码、角色权限调整后必须让旧会话失效。
 */
package com.twd.doccenter.module.system;
