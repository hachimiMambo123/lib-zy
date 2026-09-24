package com.twd.doccenter.module.auth.vo;

import com.twd.doccenter.security.LoginUser;
import lombok.Data;

import java.util.List;

/**
 * 登录态用户，返回给前端的字段与 {@link LoginUser} 对齐。
 *
 * <p>单独定义 VO 而不是直接返回会话对象，是为了让接口字段成为稳定契约：
 * 会话对象后续增删字段（例如加部门名称、角色名称缓存）不会意外改变接口返回结构。
 */
@Data
public class CurrentUserVo {

    /** 用户ID */
    private Long userId;

    /** 登录账号 */
    private String username;

    /** 真实姓名：顶部用户区展示的就是它 */
    private String realName;

    /** 所属部门ID */
    private Long deptId;

    /** 是否系统超管：true 时前端跳过权限标识判断 */
    private boolean admin;

    /** 权限标识集合，与 sys_menu.permission_code 对齐 */
    private List<String> permissions;

    /** 由登录态用户构建 */
    public static CurrentUserVo from(LoginUser loginUser) {
        CurrentUserVo vo = new CurrentUserVo();
        vo.setUserId(loginUser.getUserId());
        vo.setUsername(loginUser.getUsername());
        vo.setRealName(loginUser.getRealName());
        vo.setDeptId(loginUser.getDeptId());
        vo.setAdmin(loginUser.isAdmin());
        vo.setPermissions(loginUser.getPermissions() == null ? List.of() : List.copyOf(loginUser.getPermissions()));
        return vo;
    }
}
