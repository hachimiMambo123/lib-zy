package com.twd.doccenter.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统用户（{@code sys_user}）。
 *
 * <p>表中还留有企微／钉钉的 userid 列，本期只做本地账号体系，这些列不映射、不读写
 * （见 AGENTS.md 第 2 节，外部审批平台不在本期范围）。
 *
 * <p>{@code created_at} / {@code updated_at} 由数据库默认值维护，插入与更新时都不手工赋值。
 */
@Data
@TableName("sys_user")
public class SysUser {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录账号 */
    private String username;

    /** 密码密文：BCrypt 哈希，禁止在日志、响应、异常信息里出现 */
    private String password;

    /** 真实姓名 */
    private String realName;

    /** 手机号 */
    private String mobile;

    /** 邮箱 */
    private String email;

    /** 所属部门ID */
    private Long deptId;

    /** 岗位/职务 */
    private String jobTitle;

    /** 用户状态：1启用 0停用 */
    private Integer status;

    /** 是否系统超管：1是 0否；超管跳过权限标识校验 */
    @TableField("is_admin")
    private Integer isAdmin;

    /** 最后登录时间 */
    private LocalDateTime lastLoginTime;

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
