package com.twd.doccenter.module.system.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色查询条件（对应系统角色管理的筛选区：角色名称、角色编码、状态）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RoleQuery extends PageQuery {

    /** 角色名称，模糊匹配 */
    private String roleName;

    /** 角色编码，模糊匹配 */
    private String roleCode;

    /** 状态：1启用 0停用 */
    private Integer status;
}
