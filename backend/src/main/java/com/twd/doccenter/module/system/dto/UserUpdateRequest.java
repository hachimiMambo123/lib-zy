package com.twd.doccenter.module.system.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 编辑用户入参（需求 M03-004）。
 *
 * <p>可改字段与新增一致，但不含登录账号：账号是登录凭据的标识，创建后不可修改。
 * 密码也不在这里改——管理员用「重置密码」把密码恢复为默认值，用户本人用个人中心改密码。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserUpdateRequest extends UserBaseRequest {
}
