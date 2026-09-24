package com.twd.doccenter.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统角色（{@code sys_role}）。
 *
 * <p>{@code data_scope} 决定数据可见范围（1本人 2本部门 3本部门及下级 4全部 5自定义部门），
 * 取值 5 时以 {@code sys_role_dept_scope} 为准。数据范围在「一、登录认证」阶段只加载不裁剪，
 * 真正落到查询条件上由各业务模块实现。
 */
@Data
@TableName("sys_role")
public class SysRole {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 角色名称 */
    private String roleName;

    /** 角色编码 */
    private String roleCode;

    /** 数据权限范围：1本人 2本部门 3本部门及下级 4全部 5自定义部门 */
    private Integer dataScope;

    /** 角色状态：1启用 0停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
