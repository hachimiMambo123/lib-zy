package com.twd.doccenter.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色自定义部门数据范围（{@code sys_role_dept_scope}）。
 *
 * <p>只在 {@code sys_role.data_scope = 5}（自定义部门）时有意义；其余取值按部门层级推导，
 * 不查这张表。角色重新授权部门范围时走「先删后插」。
 */
@Data
@TableName("sys_role_dept_scope")
public class SysRoleDeptScope {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 角色ID */
    private Long roleId;

    /** 部门ID */
    private Long deptId;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;
}
