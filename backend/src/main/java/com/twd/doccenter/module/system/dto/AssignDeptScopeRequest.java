package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 分配部门范围入参（需求 M03-017）。
 *
 * <p>只在数据范围为「自定义部门」（{@code data_scope = 5}）时有意义，整表覆盖语义。
 * 其他数据范围下也允许保存：先配好部门、再把数据范围切到自定义，是线上界面能走通的顺序，
 * 服务端不为此报错，只在数据范围为自定义时要求至少选一个部门。
 */
@Data
public class AssignDeptScopeRequest {

    @NotNull(message = "请选择部门")
    private List<Long> deptIds;
}
