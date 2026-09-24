package com.twd.doccenter.module.auth.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.auth.dto.ChangePasswordRequest;
import com.twd.doccenter.module.auth.dto.UpdateProfileRequest;
import com.twd.doccenter.module.auth.service.ProfileService;
import com.twd.doccenter.module.auth.vo.ProfileVo;
import com.twd.doccenter.security.LoginUserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人中心接口：只操作当前登录用户自己的资料与密码。
 *
 * <p>路径用 {@code /api/profile} 而不是 {@code /api/system/users/{id}}：
 * 个人中心不是用户管理的入口，接口形态上就不给"改别人"留口子。
 */
@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    /** 查看本人资料 */
    @GetMapping
    public ApiResponse<ProfileVo> profile() {
        return ApiResponse.success(profileService.getProfile(LoginUserContext.requireUserId()));
    }

    /** 维护本人资料（姓名、手机号、邮箱、岗位） */
    @PutMapping
    public ApiResponse<ProfileVo> updateProfile(@Valid @RequestBody UpdateProfileRequest request,
                                                HttpServletRequest httpRequest) {
        return ApiResponse.success(profileService.updateProfile(LoginUserContext.require(), request, httpRequest));
    }

    /**
     * 修改本人密码。
     *
     * <p>成功后所有会话（含当前会话）失效，前端据此跳回登录页用新密码重新登录。
     */
    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                            HttpServletRequest httpRequest) {
        profileService.changePassword(LoginUserContext.require(), request, httpRequest);
        return ApiResponse.success();
    }
}
