package com.twd.doccenter.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.system.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户角色关联 mapper。
 *
 * <p>用户管理里「分配角色」与新增/编辑用户时的角色绑定都走这张表；
 * 重新分配时按用户先删后插，唯一索引 {@code uk_sys_user_role_user_role} 兜底。
 */
@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRole> {
}
