package com.twd.doccenter.module.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 个人中心资料维护入参。
 *
 * <p>可改字段与线上个人中心一致：姓名、手机号、邮箱、岗位。
 * 账号、所属部门、状态、角色由管理员在「三、系统管理」维护，这里不开放修改。
 */
@Data
public class UpdateProfileRequest {

    @NotBlank(message = "请输入姓名")
    @Size(max = 64, message = "姓名长度不能超过 64 个字符")
    private String realName;

    @Size(max = 32, message = "手机号长度不能超过 32 个字符")
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String mobile;

    @Size(max = 128, message = "邮箱长度不能超过 128 个字符")
    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(max = 64, message = "岗位长度不能超过 64 个字符")
    private String jobTitle;
}
