package com.twd.doccenter.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户角色关联（{@code sys_user_role}）。
 *
 * <p>只做关联查询用，写入由「三、系统管理」的用户管理维护；
 * 唯一索引 {@code uk_sys_user_role_user_role} 保证同一用户不会重复绑定同一角色。
 */
@Data
@TableName("sys_user_role")
public class SysUserRole {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 角色ID */
    private Long roleId;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;
}
