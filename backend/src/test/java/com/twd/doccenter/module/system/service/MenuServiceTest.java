package com.twd.doccenter.module.system.service;

import com.twd.doccenter.common.constant.MenuType;
import com.twd.doccenter.common.constant.MenuVisible;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.module.system.entity.SysMenu;
import com.twd.doccenter.module.system.vo.MenuTreeVo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 菜单树组装与权限标识提取的纯逻辑单测（不依赖数据库与 Redis）。
 *
 * <p>过滤规则是权限加载正确性的核心：停用菜单不能出现、按钮不能进导航但要进权限标识；
 * 这些用真实库不好覆盖全面（造数据麻烦且慢），因此在单测里把边界一次说清。
 */
class MenuServiceTest {

    private final MenuService menuService = new MenuService(null);

    @Test
    @DisplayName("目录与菜单组装成树，按钮不进导航")
    void buildNavigationTreeKeepsDirectoriesAndMenusOnly() {
        List<SysMenu> menus = List.of(
                menu(1L, 0L, "系统管理", MenuType.DIRECTORY, null),
                menu(2L, 1L, "用户管理", MenuType.MENU, "/system/users"),
                menu(3L, 2L, "新增用户", MenuType.BUTTON, null),
                menu(4L, 1L, "部门管理", MenuType.MENU, "/system/depts"),
                menu(5L, 0L, "接口权限", MenuType.API, null));

        List<MenuTreeVo> tree = menuService.buildNavigationTree(menus);

        assertThat(tree).hasSize(1);
        MenuTreeVo root = tree.get(0);
        assertThat(root.getMenuName()).isEqualTo("系统管理");
        assertThat(root.getMenuType()).isEqualTo(MenuType.DIRECTORY);
        assertThat(root.getChildren()).extracting(MenuTreeVo::getMenuName)
                .containsExactly("用户管理", "部门管理");
        // 按钮类型的子节点不挂进树里
        assertThat(root.getChildren().get(0).getChildren()).isNull();
    }

    @Test
    @DisplayName("父节点不在结果集里的节点按根节点挂出，不被静默丢弃")
    void buildNavigationTreeKeepsOrphanNodesAsRoots() {
        List<SysMenu> menus = List.of(
                menu(2L, 1L, "用户管理", MenuType.MENU, "/system/users"),
                menu(4L, 9L, "孤立菜单", MenuType.MENU, "/orphan"));

        List<MenuTreeVo> tree = menuService.buildNavigationTree(menus);

        assertThat(tree).extracting(MenuTreeVo::getMenuName)
                .containsExactlyInAnyOrder("用户管理", "孤立菜单");
    }

    @Test
    @DisplayName("隐藏菜单仍下发（前端要注册路由），由前端决定是否进左侧导航")
    void buildNavigationTreeKeepsHiddenMenus() {
        List<SysMenu> menus = List.of(
                menu(10L, 0L, "隐藏页", MenuType.MENU, "/hidden", MenuVisible.HIDDEN));

        List<MenuTreeVo> tree = menuService.buildNavigationTree(menus);

        assertThat(tree).hasSize(1);
        assertThat(tree.get(0).getVisible()).isEqualTo(MenuVisible.HIDDEN);
    }

    @Test
    @DisplayName("权限标识取全部非空 permission_code，含按钮与接口；去重并保持稳定顺序")
    void extractPermissionCodesCoversAllMenuTypes() {
        List<SysMenu> menus = List.of(
                permissionMenu(1L, MenuType.DIRECTORY, "system"),
                permissionMenu(2L, MenuType.MENU, "system:user:view"),
                permissionMenu(3L, MenuType.BUTTON, "system:user:add"),
                permissionMenu(4L, MenuType.API, "system:user:export"),
                permissionMenu(5L, MenuType.BUTTON, "system:user:add"),
                permissionMenu(6L, MenuType.BUTTON, "  "),
                permissionMenu(7L, MenuType.BUTTON, null));

        Set<String> codes = menuService.extractPermissionCodes(menus);

        assertThat(codes).containsExactly("system", "system:user:view", "system:user:add", "system:user:export");
    }

    @Test
    @DisplayName("没有任何菜单时返回空树与空权限集合，不抛异常")
    void emptyMenusProduceEmptyResult() {
        assertThat(menuService.buildNavigationTree(List.of())).isEmpty();
        assertThat(menuService.extractPermissionCodes(List.of())).isEmpty();
    }

    private SysMenu menu(Long id, Long parentId, String name, int menuType, String path) {
        return menu(id, parentId, name, menuType, path, MenuVisible.VISIBLE);
    }

    private SysMenu menu(Long id, Long parentId, String name, int menuType, String path, int visible) {
        SysMenu menu = new SysMenu();
        menu.setId(id);
        menu.setParentId(parentId);
        menu.setMenuName(name);
        menu.setMenuType(menuType);
        menu.setPath(path);
        menu.setVisible(visible);
        menu.setStatus(EnableStatus.ENABLED);
        menu.setSortNo(0);
        return menu;
    }

    private SysMenu permissionMenu(Long id, int menuType, String permissionCode) {
        SysMenu menu = menu(id, 0L, "节点" + id, menuType, null);
        menu.setPermissionCode(permissionCode);
        return menu;
    }
}
