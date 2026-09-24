package com.twd.doccenter.common.constant;

/**
 * 角色数据范围字典：{@code sys_role.data_scope}（AGENTS.md 第 6 节）。
 *
 * <p>取值 5（自定义部门）时以 {@code sys_role_dept_scope} 为准，其余取值按部门层级推导。
 * 页面上的显示顺序与线上系统一致（由大到小）：全部数据、本部门及下级、本部门、本人数据、自定义部门。
 */
public final class DataScope {

    /** 仅本人 */
    public static final int SELF = 1;

    /** 本部门 */
    public static final int DEPT = 2;

    /** 本部门及下级 */
    public static final int DEPT_AND_CHILDREN = 3;

    /** 全部数据 */
    public static final int ALL = 4;

    /** 自定义部门（明细在 sys_role_dept_scope） */
    public static final int CUSTOM_DEPT = 5;

    private DataScope() {
    }

    /** 是否为合法取值，用于服务端校验前端传入的 dataScope */
    public static boolean isValid(Integer dataScope) {
        return dataScope != null && dataScope >= SELF && dataScope <= CUSTOM_DEPT;
    }
}
