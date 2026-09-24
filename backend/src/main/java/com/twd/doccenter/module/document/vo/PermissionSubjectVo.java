package com.twd.doccenter.module.document.vo;

import lombok.Data;

/**
 * 权限规则的主体候选项（「添加权限」弹窗的「主体选择」下拉用）。
 *
 * <p>由文档模块自己提供而不是复用系统管理的下拉：能配分类权限的人不一定有
 * {@code system:role:view} / {@code system:dept:view} / {@code system:user:view} 这些系统管理权限。
 */
@Data
public class PermissionSubjectVo {

    /** 主体ID */
    private Long id;

    /** 主体名称（角色名 / 部门名 / 用户姓名） */
    private String name;

    /** 主体编码（角色编码 / 部门编码 / 登录账号），同名时用于区分 */
    private String code;
}
