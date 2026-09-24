package com.twd.doccenter.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.system.entity.SysRoleMenu;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色菜单关联 mapper。
 *
 * <p>重新授权时按角色删除后批量插入，因此除 {@code BaseMapper} 的插入与删除外不需要额外 SQL。
 */
@Mapper
public interface SysRoleMenuMapper extends BaseMapper<SysRoleMenu> {
}
