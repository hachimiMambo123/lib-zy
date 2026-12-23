package com.twd.doccenter.module.system.vo;

import lombok.Data;
import java.time.LocalDateTime;

/** 检查所需的最小用户投影，不读取密码与外部平台信息。 */
@Data
public class AccountCheckUserVo {
    private Long id;
    private String username;
    private String realName;
    private String mobile;
    private String email;
    private Long deptId;
    private Long existingDeptId;
    private Integer deptStatus;
    private Integer status;
    private Integer isAdmin;
    private LocalDateTime lastLoginTime;
    private LocalDateTime createdAt;
}
