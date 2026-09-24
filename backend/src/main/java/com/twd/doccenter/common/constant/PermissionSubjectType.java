package com.twd.doccenter.common.constant;

/**
 * 权限规则主体类型字典：{@code doc_permission_rule.subject_type}（AGENTS.md 第 6 节）。
 *
 * <p>与线上「添加权限」弹窗里的「主体类型」下拉一致：角色 / 部门 / 用户。
 */
public final class PermissionSubjectType {

    /** 角色 */
    public static final int ROLE = 1;

    /** 部门 */
    public static final int DEPT = 2;

    /** 用户 */
    public static final int USER = 3;

    private PermissionSubjectType() {
    }
}
