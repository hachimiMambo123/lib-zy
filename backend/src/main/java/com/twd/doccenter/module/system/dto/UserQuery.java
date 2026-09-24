package com.twd.doccenter.module.system.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户查询条件（对应需求 M03-001：按登录账号、真实姓名、部门、状态查询）。
 *
 * <p>四个条件都是可选，全部为空即查全部；三个文本条件按模糊匹配。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserQuery extends PageQuery {

    /** 登录账号，模糊匹配 */
    private String username;

    /** 真实姓名，模糊匹配 */
    private String realName;

    /** 所属部门ID，精确匹配 */
    private Long deptId;

    /** 状态：1启用 0停用 */
    private Integer status;
}
