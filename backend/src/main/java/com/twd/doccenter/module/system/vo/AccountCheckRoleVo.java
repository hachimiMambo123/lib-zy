package com.twd.doccenter.module.system.vo;

import lombok.Data;

@Data
public class AccountCheckRoleVo {
    private Long userId;
    private Long roleId;
    private String roleName;
    private Integer dataScope;
}
