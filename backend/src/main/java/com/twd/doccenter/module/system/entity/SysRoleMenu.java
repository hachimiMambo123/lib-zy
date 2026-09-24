package com.twd.doccenter.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色菜单关联（{@code sys_role_menu}）。
 *
 * <p>角色可见范围与可操作范围的唯一来源：目录、菜单、按钮、接口四类节点都记在这里，
 * 用户登录时按「用户 → 角色 → 菜单」取并集，得到菜单树与权限标识集合。
 *
 * <p>唯一索引 {@code uk_sys_role_menu_role_menu} 保证同一角色不会重复绑定同一菜单，
 * 重新授权走「先删后插」，批量插入时由该索引兜底。
 */
@Data
@TableName("sys_role_menu")
public class SysRoleMenu {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 角色ID */
    private Long roleId;

    /** 菜单ID */
    private Long menuId;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;
}
