package com.twd.doccenter.module.system.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 用户详情（编辑抽屉与「分配角色」弹窗用）。
 *
 * <p>在列表行字段之上补 {@code roleIds}（编辑时回显已选角色）与 {@code remark}。
 * 密码相关字段一律不返回。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserDetailVo extends UserVo {

    /** 已分配的角色ID集合 */
    private List<Long> roleIds;

    /** 备注 */
    private String remark;
}
