package com.twd.doccenter.module.auth.vo;

import lombok.Data;

/**
 * 个人中心资料，字段与线上个人中心页一致：账号（只读）、姓名、手机号、邮箱、岗位。
 *
 * <p>不含密码、状态、角色等敏感或管理员维护的字段——个人中心不做权限提升的入口。
 */
@Data
public class ProfileVo {

    /** 登录账号（只读展示） */
    private String username;

    /** 真实姓名 */
    private String realName;

    /** 手机号 */
    private String mobile;

    /** 邮箱 */
    private String email;

    /** 岗位/职务 */
    private String jobTitle;
}
