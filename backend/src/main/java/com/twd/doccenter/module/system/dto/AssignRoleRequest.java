package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 分配角色入参（需求 M03-005 / M03-019）。
 *
 * <p>整表覆盖语义：请求里的角色集合就是该用户最终的完整角色集合，
 * 空数组表示收回全部角色。角色ID必须存在且启用，否则整体拒绝。
 */
@Data
public class AssignRoleRequest {

    @NotNull(message = "请选择角色")
    private List<Long> roleIds;
}
