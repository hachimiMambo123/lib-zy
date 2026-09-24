package com.twd.doccenter.common.constant;

/**
 * 菜单类型字典：{@code sys_menu.menu_type}（AGENTS.md 第 6 节）。
 *
 * <p>左侧导航只渲染目录与菜单；按钮与接口用于承载权限标识，不参与导航渲染。
 */
public final class MenuType {

    /** 目录 */
    public static final int DIRECTORY = 1;

    /** 菜单 */
    public static final int MENU = 2;

    /** 按钮 */
    public static final int BUTTON = 3;

    /** 接口 */
    public static final int API = 4;

    private MenuType() {
    }
}
