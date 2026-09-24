package com.twd.doccenter.common.constant;

/**
 * 通用启停状态字典（AGENTS.md 第 6 节）。
 *
 * <p>用户、部门、角色、菜单、配置、分类、扩展字段的状态列共用这两个取值，
 * 前后端、判空逻辑必须一致，不要在业务代码里裸写 0 / 1。
 */
public final class EnableStatus {

    /** 启用 */
    public static final int ENABLED = 1;

    /** 停用 */
    public static final int DISABLED = 0;

    private EnableStatus() {
    }
}
