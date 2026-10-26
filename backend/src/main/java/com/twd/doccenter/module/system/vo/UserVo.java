package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户列表行（对应系统用户管理列表列：登录账号、真实姓名、手机号、邮箱、部门、岗位/职务、
 * 状态、最后登录、创建时间）。
 *
 * <p>不含密码、角色明细与备注：列表只用于识别与定位，明细走详情接口。
 */
@Data
public class UserVo {

    /** 用户ID */
    private Long id;

    /** 登录账号 */
    private String username;

    /** 真实姓名 */
    private String realName;

    /** 手机号 */
    private String mobile;

    /** 邮箱 */
    private String email;

    /** 所属部门ID */
    private Long deptId;

    /** 所属部门名称（关联 sys_dept 查出，列表直接展示） */
    private String deptName;

    /** 岗位/职务 */
    private String jobTitle;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 是否系统超管：1是 0否；超管账号不允许删除，前端据此隐藏删除入口 */
    private Integer isAdmin;

    /** 最后登录时间 */
    private LocalDateTime lastLoginTime;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
