package com.twd.doccenter.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.MenuVisible;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.common.tx.AfterCommit;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.system.dto.MenuSaveRequest;
import com.twd.doccenter.module.system.entity.SysMenu;
import com.twd.doccenter.module.system.entity.SysRoleMenu;
import com.twd.doccenter.module.system.mapper.SysMenuMapper;
import com.twd.doccenter.module.system.mapper.SysRoleMenuMapper;
import com.twd.doccenter.module.system.vo.MenuNodeVo;
import com.twd.doccenter.security.LoginSessionStore;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 菜单管理（需求 M03-013 / M03-014）。
 *
 * <p>这张表同时承载三件事：左侧导航（path / component / icon）、页面按钮（menu_type = 3）、
 * 接口权限（permission_code）。因此这里的每次改动都可能改变别人的权限集合，两条配套规则：
 * <ul>
 *   <li><b>改完让相关用户重新登录</b>：菜单的权限标识或启停状态变化后，清掉"其角色绑定了该菜单"
 *       的用户会话，否则旧会话仍带着过期的权限标识（AGENTS.md 第 7 节）；</li>
 *   <li><b>删除有下级时拒绝</b>：先删子项再删父项，避免留下一批 parent_id 指向不存在节点的孤儿菜单。</li>
 * </ul>
 *
 * <p>与导航加载（{@code MenuService}）的分工：那边只负责"按用户取启用的菜单并组树"，
 * 这里负责维护菜单本身，两者共用同一张表但用途不同。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MenuManageService {

    /** {@code sys_menu.parent_id} 的根节点取值 */
    private static final long ROOT_PARENT_ID = 0L;

    private static final String BIZ_CREATE = "MENU_INSERT";
    private static final String BIZ_UPDATE = "MENU_UPDATE";
    private static final String BIZ_DELETE = "MENU_DELETE";

    private final SysMenuMapper sysMenuMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final LoginSessionStore loginSessionStore;
    private final OperLogService operLogService;

    /** 菜单树（含停用菜单：管理界面要能看见并改回来） */
    public List<MenuNodeVo> tree() {
        List<SysMenu> menus = allMenusOrdered();
        Map<Long, MenuNodeVo> nodeMap = new LinkedHashMap<>();
        for (SysMenu menu : menus) {
            nodeMap.put(menu.getId(), toVo(menu));
        }

        List<MenuNodeVo> roots = new ArrayList<>();
        for (MenuNodeVo node : nodeMap.values()) {
            MenuNodeVo parent = node.getParentId() == null ? null : nodeMap.get(node.getParentId());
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

    /** 菜单详情（编辑抽屉回显） */
    public MenuNodeVo detail(Long id) {
        return toVo(requireMenu(id));
    }

    /** 新增菜单（可新增目录、菜单、按钮、接口四类节点） */
    @Transactional
    public Long create(MenuSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        Long parentId = normalizeParentId(request.getParentId());
        requireParentExists(parentId);
        String permissionCode = trimToNull(request.getPermissionCode());
        requirePermissionCodeAvailable(permissionCode, null);

        SysMenu menu = new SysMenu();
        menu.setParentId(parentId);
        menu.setMenuName(request.getMenuName().trim());
        menu.setMenuType(request.getMenuType());
        menu.setPath(trimToNull(request.getPath()));
        menu.setComponent(trimToNull(request.getComponent()));
        menu.setPermissionCode(permissionCode);
        menu.setIcon(trimToNull(request.getIcon()));
        menu.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        menu.setVisible(request.getVisible() == null ? MenuVisible.VISIBLE : request.getVisible());
        menu.setStatus(request.getStatus() == null ? EnableStatus.ENABLED : request.getStatus());
        menu.setRemark(trimToNull(request.getRemark()));
        menu.setCreatedBy(operator.getUserId());
        menu.setUpdatedBy(operator.getUserId());
        sysMenuMapper.insert(menu);

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_CREATE, menu.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增菜单成功 menuId={} name={} 操作人={}", menu.getId(), menu.getMenuName(), operator.getUsername());
        return menu.getId();
    }

    /** 编辑菜单；权限标识或启停状态变化后，其角色绑定该菜单的用户需要重新登录 */
    @Transactional
    public void update(Long id, MenuSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        SysMenu existing = requireMenu(id);
        Long parentId = normalizeParentId(request.getParentId());
        requireParentExists(parentId);
        requireNotSelfOrDescendant(id, parentId);
        String permissionCode = trimToNull(request.getPermissionCode());
        requirePermissionCodeAvailable(permissionCode, id);

        SysMenu update = new SysMenu();
        update.setId(id);
        update.setParentId(parentId);
        update.setMenuName(request.getMenuName().trim());
        update.setMenuType(request.getMenuType());
        update.setPath(trimToNull(request.getPath()));
        update.setComponent(trimToNull(request.getComponent()));
        update.setPermissionCode(permissionCode);
        update.setIcon(trimToNull(request.getIcon()));
        update.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        update.setVisible(request.getVisible() == null ? MenuVisible.VISIBLE : request.getVisible());
        update.setStatus(request.getStatus() == null ? EnableStatus.ENABLED : request.getStatus());
        update.setRemark(trimToNull(request.getRemark()));
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = sysMenuMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        if (permissionChanged(existing, update)) {
            invalidateAffectedSessions(id);
        }
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_UPDATE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
    }

    /** 删除菜单：有下级时拒绝；同时清掉角色与它的绑定关系 */
    @Transactional
    public void delete(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        SysMenu menu = requireMenu(id);
        Long childCount = sysMenuMapper.selectCount(Wrappers.<SysMenu>lambdaQuery()
                .eq(SysMenu::getParentId, id));
        if (childCount != null && childCount > 0) {
            String message = "该菜单存在下级菜单（共 " + childCount + " 个），请先删除下级";
            fail(BIZ_DELETE, id, operator, message, httpRequest);
        }

        sysMenuMapper.deleteById(id);
        // 角色菜单关联是纯粹的授权关系，菜单没了就一并清理，否则会留下指向空菜单的授权记录
        sysRoleMenuMapper.delete(Wrappers.<SysRoleMenu>lambdaQuery().eq(SysRoleMenu::getMenuId, id));

        invalidateAffectedSessions(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_DELETE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除菜单 menuId={} name={} 操作人={}", id, menu.getMenuName(), operator.getUsername());
    }

    private List<SysMenu> allMenusOrdered() {
        return sysMenuMapper.selectList(Wrappers.<SysMenu>lambdaQuery()
                .orderByAsc(SysMenu::getParentId)
                .orderByAsc(SysMenu::getSortNo)
                .orderByAsc(SysMenu::getId));
    }

    private SysMenu requireMenu(Long id) {
        SysMenu menu = id == null ? null : sysMenuMapper.selectById(id);
        if (menu == null) {
            throw new BizException("菜单不存在或已被删除，请刷新后重试");
        }
        return menu;
    }

    private Long normalizeParentId(Long parentId) {
        return parentId == null ? ROOT_PARENT_ID : parentId;
    }

    private void requireParentExists(Long parentId) {
        if (parentId == ROOT_PARENT_ID) {
            return;
        }
        if (sysMenuMapper.selectById(parentId) == null) {
            throw new BizException("上级菜单不存在，请刷新后重试");
        }
    }

    private void requireNotSelfOrDescendant(Long menuId, Long parentId) {
        if (Objects.equals(menuId, parentId)) {
            throw new BizException("上级菜单不能是自己");
        }
        if (parentId == ROOT_PARENT_ID) {
            return;
        }
        List<SysMenu> all = sysMenuMapper.selectList(null);
        Map<Long, List<Long>> childrenByParent = new LinkedHashMap<>();
        for (SysMenu menu : all) {
            childrenByParent.computeIfAbsent(menu.getParentId(), key -> new ArrayList<>()).add(menu.getId());
        }
        List<Long> pending = new ArrayList<>(childrenByParent.getOrDefault(menuId, List.of()));
        while (!pending.isEmpty()) {
            Long current = pending.remove(0);
            if (Objects.equals(current, parentId)) {
                throw new BizException("上级菜单不能是自己的下级菜单");
            }
            pending.addAll(childrenByParent.getOrDefault(current, List.of()));
        }
    }

    /** 权限标识唯一（数据库唯一索引兜底，这里先给出可读提示） */
    private void requirePermissionCodeAvailable(String permissionCode, Long excludeId) {
        if (permissionCode == null) {
            return;
        }
        Long count = sysMenuMapper.selectCount(Wrappers.<SysMenu>lambdaQuery()
                .eq(SysMenu::getPermissionCode, permissionCode)
                .ne(excludeId != null, SysMenu::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException("权限标识已存在：" + permissionCode);
        }
    }

    /**
     * 只有会影响权限判定的字段变化才需要踢会话。
     *
     * <p>权限标识、启停状态、菜单类型任一变化都可能让"旧会话里的权限集合"与库里的授权对不上；
     * 单纯改名称、图标、排序号不影响权限，不必让用户重新登录。
     */
    private boolean permissionChanged(SysMenu existing, SysMenu update) {
        return !Objects.equals(existing.getPermissionCode(), update.getPermissionCode())
                || !Objects.equals(existing.getStatus(), update.getStatus())
                || !Objects.equals(existing.getMenuType(), update.getMenuType());
    }

    private void invalidateAffectedSessions(Long menuId) {
        List<Long> userIds = sysMenuMapper.selectAffectedUserIds(menuId);
        if (userIds.isEmpty()) {
            return;
        }
        AfterCommit.run(() -> {
            int removed = 0;
            for (Long userId : userIds) {
                removed += loginSessionStore.removeAllByUser(userId);
            }
            log.info("菜单变更，已失效相关用户会话 menuId={} 用户数={} 会话数={}", menuId, userIds.size(), removed);
        });
    }

    private MenuNodeVo toVo(SysMenu menu) {
        MenuNodeVo vo = new MenuNodeVo();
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
        vo.setRemark(menu.getRemark());
        vo.setCreatedAt(menu.getCreatedAt());
        return vo;
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message, HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.SYSTEM, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
