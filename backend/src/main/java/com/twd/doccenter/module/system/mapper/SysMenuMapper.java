package com.twd.doccenter.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.system.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 系统菜单 mapper。
 *
 * <p>登录后加载菜单与权限标识需要「用户 → 角色 → 菜单」三表关联，用 SQL 表达比条件构造器清楚，
 * 因此这两条查询写在 XML 里（{@code resources/mapper/system/SysMenuMapper.xml}）。
 */
@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {

    /**
     * 查询全部启用菜单，按父级与排序号排列（系统超管用）。
     */
    List<SysMenu> selectEnabledMenus();

    /**
     * 按用户的角色查询启用菜单，按父级与排序号排列。
     *
     * <p>只取启用状态的角色：角色被停用后，其对应菜单不再下发，用户重新登录即失去相应入口。
     * 用户未绑定任何角色（或角色全部停用）时返回空集合，不会退化成"看到全部菜单"。
     */
    List<SysMenu> selectEnabledMenusByUserId(@Param("userId") Long userId);

    /**
     * 查询被该菜单影响到的用户ID（其角色绑定了这个菜单）。
     *
     * <p>菜单的权限标识或启停状态变化后，这些用户会话里缓存的权限标识集合就过期了，
     * 需要让他们重新登录（AGENTS.md 第 7 节：角色权限调整后旧会话必须失效）。
     */
    List<Long> selectAffectedUserIds(@Param("menuId") Long menuId);
}
