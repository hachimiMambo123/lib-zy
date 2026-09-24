package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 新增／编辑用户的公共字段（字段口径与线上「新增用户」表单一致：
 * 真实姓名、手机号、邮箱、部门、岗位/职务、角色、状态、备注）。
 *
 * <p>手机号与邮箱的校验规则与个人中心同一套：留空表示不填，填了就必须合法。
 * 密码不在入参里——新增与重置都使用默认密码，由管理员通知用户登录后自行修改（需求 M03-002 / M03-006）。
 */
@Data
public class UserBaseRequest {

    @NotBlank(message = "请输入姓名")
    @Size(max = 64, message = "姓名长度不能超过 64 个字符")
    private String realName;

    @Size(max = 32, message = "手机号长度不能超过 32 个字符")
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String mobile;

    @Size(max = 128, message = "邮箱长度不能超过 128 个字符")
    @Email(message = "邮箱格式不正确")
    private String email;

    /** 所属部门ID，可不选 */
    private Long deptId;

    @Size(max = 64, message = "岗位长度不能超过 64 个字符")
    private String jobTitle;

    /** 角色ID集合，为空表示不分配角色（该用户登录后看不到任何菜单） */
    private List<Long> roleIds;

    /** 状态：1启用 0停用，为空时按启用处理 */
    private Integer status;

    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}
