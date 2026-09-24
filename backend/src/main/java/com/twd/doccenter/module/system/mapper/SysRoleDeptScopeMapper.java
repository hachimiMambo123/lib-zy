package com.twd.doccenter.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.system.entity.SysRoleDeptScope;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色自定义部门范围 mapper。
 *
 * <p>批量授权方式与 {@link SysRoleMenuMapper} 相同：按角色先删后插。
 */
@Mapper
public interface SysRoleDeptScopeMapper extends BaseMapper<SysRoleDeptScope> {
}
