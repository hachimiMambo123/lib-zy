package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色列表行（对应线上角色管理列：角色名称、角色编码、数据范围、状态、备注、创建时间）。
 */
@Data
public class RoleVo {

    /** 角色ID */
    private Long id;

    /** 角色名称 */
    private String roleName;

    /** 角色编码 */
    private String roleCode;

    /** 数据权限范围：1本人 2本部门 3本部门及下级 4全部 5自定义部门 */
    private Integer dataScope;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
