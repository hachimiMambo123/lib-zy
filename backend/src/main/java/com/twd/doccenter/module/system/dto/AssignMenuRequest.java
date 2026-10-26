package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 分配菜单范围入参（需求 M03-016）。
 *
 * <p>整表覆盖语义：请求里的菜单集合就是该角色最终的完整可见范围（目录、菜单、按钮、接口四类都算），
 * 空数组表示收回全部菜单。服务端只校验菜单是否存在，不强制父子配套——
 * 系统授权界面给了「父子级联动」开关，说明半选状态（只授子节点）是被允许的。
 */
@Data
public class AssignMenuRequest {

    @NotNull(message = "请选择菜单")
    private List<Long> menuIds;
}
