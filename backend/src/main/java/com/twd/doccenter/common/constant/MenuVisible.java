package com.twd.doccenter.common.constant;

/**
 * 菜单可见性字典：{@code sys_menu.visible}（AGENTS.md 第 6 节）。
 *
 * <p>隐藏的菜单仍参与权限校验（其权限标识照常下发），只是不出现在左侧导航里。
 */
public final class MenuVisible {

    /** 可见 */
    public static final int VISIBLE = 1;

    /** 隐藏 */
    public static final int HIDDEN = 0;

    private MenuVisible() {
    }
}
