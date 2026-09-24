package com.twd.doccenter.module.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改密码入参。
 *
 * <p>确认密码在服务端也要校验：只靠前端一致只是体验，绕过页面直接调接口同样要被挡下（AGENTS.md 第 7 节）。
 * 新旧密码是否相同、旧密码是否正确在 service 里判断。
 */
@Data
public class ChangePasswordRequest {

    @NotBlank(message = "请输入旧密码")
    @Size(max = 64, message = "旧密码长度不能超过 64 个字符")
    private String oldPassword;

    @NotBlank(message = "请输入新密码")
    @Size(min = 6, max = 32, message = "新密码长度需为 6-32 个字符")
    private String newPassword;

    @NotBlank(message = "请再次输入新密码")
    private String confirmPassword;
}
