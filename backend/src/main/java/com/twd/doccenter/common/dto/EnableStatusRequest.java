package com.twd.doccenter.common.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 启停状态入参：用户、部门、角色三处的「启用 / 停用」共用。
 *
 * <p>只接受 1（启用）与 0（停用）两个取值，取值字典见 AGENTS.md 第 6 节；
 * 服务端据此与数据库当前值比较，状态没变时直接返回，避免无意义的写与日志。
 */
@Data
public class EnableStatusRequest {

    @NotNull(message = "请选择状态")
    @Min(value = 0, message = "状态取值不正确")
    @Max(value = 1, message = "状态取值不正确")
    private Integer status;
}
