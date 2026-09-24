package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增／编辑角色入参（需求 M03-015）。
 *
 * <p>字段口径与线上「新增角色」表单一致：角色名称、角色编码、数据范围、状态、备注。
 * 菜单范围与部门范围不在这个接口里改，分别走「分配菜单」「分配部门范围」，避免一次提交里
 * 混着三类变更时说不清是哪一步失败。
 */
@Data
public class RoleSaveRequest {

    @NotBlank(message = "请输入角色名称")
    @Size(max = 64, message = "角色名称长度不能超过 64 个字符")
    private String roleName;

    @NotBlank(message = "请输入角色编码")
    @Size(min = 2, max = 64, message = "角色编码长度需为 2-64 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "角色编码只能包含字母、数字和下划线")
    private String roleCode;

    /** 数据权限范围：1本人 2本部门 3本部门及下级 4全部 5自定义部门 */
    @NotNull(message = "请选择数据范围")
    @Min(value = 1, message = "数据范围取值不正确")
    @Max(value = 5, message = "数据范围取值不正确")
    private Integer dataScope;

    /** 状态：1启用 0停用，为空时按启用处理 */
    private Integer status;

    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}
