package com.twd.doccenter.module.auth.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.auth.dto.LoginRequest;
import com.twd.doccenter.module.auth.service.AuthService;
import com.twd.doccenter.module.auth.vo.CurrentUserVo;
import com.twd.doccenter.module.auth.vo.LoginVo;
import com.twd.doccenter.module.system.vo.MenuTreeVo;
import com.twd.doccenter.security.BearerTokenResolver;
import com.twd.doccenter.security.LoginUserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 登录认证接口。
 *
 * <p>只有 {@code /api/auth/login} 在免登录放行清单里（见 {@code app.security.permit-urls}），
 * 其余三个接口都要带令牌：{@code /me} 与 {@code /menus} 靠令牌换当前用户与菜单，
 * {@code /logout} 靠令牌定位要删除的会话。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final BearerTokenResolver bearerTokenResolver;

    /** 账号密码登录 */
    @PostMapping("/login")
    public ApiResponse<LoginVo> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(authService.login(request, httpRequest));
    }

    /** 退出登录：删除当前令牌对应的会话 */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest httpRequest) {
        authService.logout(bearerTokenResolver.resolve(httpRequest));
        return ApiResponse.success();
    }

    /** 当前登录用户（含权限标识）：刷新页面、多标签页打开时用它恢复登录态 */
    @GetMapping("/me")
    public ApiResponse<CurrentUserVo> me() {
        return ApiResponse.success(authService.currentUser(LoginUserContext.require()));
    }

    /** 当前登录用户的导航菜单树 */
    @GetMapping("/menus")
    public ApiResponse<List<MenuTreeVo>> menus() {
        return ApiResponse.success(authService.navigationMenus(LoginUserContext.require()));
    }
}
