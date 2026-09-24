package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 新增用户入参（需求 M03-002）。
 *
 * <p>登录账号只在新增时可填：它是登录凭据的标识，编辑时不允许改（改了等于换了个账号，
 * 历史日志里的账号名会对不上），因此单独放在新增入参里而不是公共字段里。
 *
 * <p>账号允许字母、数字、下划线、点、中划线，2–64 位；不允许空白字符，
 * 否则登录页复制粘贴账号时容易带上看不见的空格。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserCreateRequest extends UserBaseRequest {

    @NotBlank(message = "请输入登录账号")
    @Size(min = 2, max = 64, message = "登录账号长度需为 2-64 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_.-]+$", message = "登录账号只能包含字母、数字、下划线、点和中划线")
    private String username;
}
