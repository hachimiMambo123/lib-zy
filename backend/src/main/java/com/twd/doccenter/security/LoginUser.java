package com.twd.doccenter.security;

import lombok.Data;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

/**
 * 登录态用户。
 *
 * <p>刻意只放基础类型：本对象会以 JSON 形式缓存在 Redis 里，字段保持简单可以避开
 * 序列化模块问题。权限标识集合与 {@code sys_menu.permission_code} 对齐。
 */
@Data
public class LoginUser implements Serializable {

    private Long userId;

    private String username;

    private String realName;

    private Long deptId;

    /** 是否系统超管：超管跳过权限标识校验 */
    private boolean admin;

    /** 权限标识集合，前端按钮显隐与后端接口校验共用同一套取值 */
    private Set<String> permissions = new HashSet<>();

    /**
     * 本次会话的令牌标识（JWT 的 jti）。
     *
     * <p>登录时写入：有了它，业务代码不必重新解析请求头就能定位当前会话
     * （改资料后刷新会话、按会话退出登录等）。
     */
    private String tokenId;
}
