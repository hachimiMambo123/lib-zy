package com.twd.doccenter.module.system.service;

import com.twd.doccenter.common.constant.MenuType;
import com.twd.doccenter.module.system.entity.SysMenu;
import com.twd.doccenter.module.system.mapper.SysMenuMapper;
import com.twd.doccenter.module.system.vo.MenuTreeVo;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 菜单与权限标识加载（对应需求 M01-004：登录后按角色加载菜单与权限标识）。
 *
 * <p>数据来源固定是 {@code sys_menu}：超管取全部启用菜单，普通用户按 {@code sys_user_role}
 * → {@code sys_role}（只认启用角色）→ {@code sys_role_menu} 取并集。
 *
 * <p>权限标识集合与菜单树都从同一次查询结果派生，避免"界面能看见但按钮没权限"这类口径不一致。
 */
@Service
@RequiredArgsConstructor
public class MenuService {

    private final SysMenuMapper sysMenuMapper;

    /** 按登录用户加载启用菜单（未做树形组装，供菜单树与权限标识共用） */
    public List<SysMenu> loadUserMenus(LoginUser loginUser) {
        return loginUser.isAdmin() ? sysMenuMapper.selectEnabledMenus()
                : sysMenuMapper.selectEnabledMenusByUserId(loginUser.getUserId());
    }

    /**
     * 组装导航树：只保留目录与菜单两类节点。
     *
     * <p>两种情况要处理干净：
     * <ul>
     *   <li>父节点不在结果集里（例如角色只授了子菜单）——把该节点当根节点挂出，避免被静默丢弃；</li>
     *   <li>停用、隐藏的处理不在这里——停用菜单已在 SQL 里过滤，隐藏菜单（visible = 0）
     *       仍要下发给前端注册路由，只是不进左侧导航。</li>
     * </ul>
     */
    public List<MenuTreeVo> buildNavigationTree(List<SysMenu> menus) {
        Map<Long, MenuTreeVo> nodeMap = new LinkedHashMap<>();
        for (SysMenu menu : menus) {
            if (!isNavigationNode(menu)) {
                continue;
            }
            nodeMap.put(menu.getId(), toVo(menu));
        }

        List<MenuTreeVo> roots = new ArrayList<>();
        for (MenuTreeVo node : nodeMap.values()) {
            MenuTreeVo parent = node.getParentId() == null ? null : nodeMap.get(node.getParentId());
            if (parent == null) {
                roots.add(node);
                continue;
            }
            if (parent.getChildren() == null) {
                parent.setChildren(new ArrayList<>());
            }
            parent.getChildren().add(node);
        }
        return roots;
    }

    /**
     * 提取权限标识集合：菜单、按钮、接口三类节点的 {@code permission_code} 都算数，
     * 因为按钮显隐与接口鉴权用的是同一套标识（AGENTS.md 第 7 节）。
     */
    public Set<String> extractPermissionCodes(List<SysMenu> menus) {
        Set<String> codes = new LinkedHashSet<>();
        for (SysMenu menu : menus) {
            String permissionCode = menu.getPermissionCode();
            if (permissionCode != null && !permissionCode.isBlank()) {
                codes.add(permissionCode.trim());
            }
        }
        return codes;
    }

    private boolean isNavigationNode(SysMenu menu) {
        return menu.getMenuType() != null
                && (menu.getMenuType() == MenuType.DIRECTORY || menu.getMenuType() == MenuType.MENU);
    }

    private MenuTreeVo toVo(SysMenu menu) {
        MenuTreeVo vo = new MenuTreeVo();
        vo.setId(menu.getId());
        vo.setParentId(menu.getParentId());
        vo.setMenuName(menu.getMenuName());
        vo.setMenuType(menu.getMenuType());
        vo.setPath(menu.getPath());
        vo.setComponent(menu.getComponent());
        vo.setPermissionCode(menu.getPermissionCode());
        vo.setIcon(menu.getIcon());
        vo.setSortNo(menu.getSortNo());
        vo.setVisible(menu.getVisible());
        vo.setStatus(menu.getStatus());
        return vo;
    }
}
