package com.twd.doccenter.module.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 登录入参（对应需求 M01-001）。
 *
 * <p>只做"非空 + 长度上限"这类与安全无关的基础校验；账号是否存在、密码是否正确、账号是否启用
 * 一律在 service 里判断，避免把账号信息从参数校验的错误提示里泄露出去。
 */
@Data
public class LoginRequest {

    @NotBlank(message = "请输入账号")
    @Size(max = 64, message = "账号长度不能超过 64 个字符")
    private String username;

    @NotBlank(message = "请输入密码")
    @Size(max = 64, message = "密码长度不能超过 64 个字符")
    private String password;
}
