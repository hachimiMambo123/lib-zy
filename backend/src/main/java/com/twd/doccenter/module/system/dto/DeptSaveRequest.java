package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增／编辑部门入参（需求 M03-010 / M03-011）。
 *
 * <p>字段口径与线上「新增部门」表单一致：上级部门、部门名称、部门编码、负责人、排序、状态、备注。
 * 只有部门名称必填；上级部门为空按顶级部门处理（{@code parent_id = 0}）。
 */
@Data
public class DeptSaveRequest {

    /** 上级部门ID，为空表示顶级部门 */
    private Long parentId;

    @NotBlank(message = "请输入部门名称")
    @Size(max = 128, message = "部门名称长度不能超过 128 个字符")
    private String deptName;

    @Size(max = 64, message = "部门编码长度不能超过 64 个字符")
    private String deptCode;

    /** 负责人用户ID，可不指定 */
    private Long leaderUserId;

    /** 排序号，越小越靠前，为空按 0 处理 */
    private Integer sortNo;

    /** 状态：1启用 0停用，为空时按启用处理 */
    private Integer status;

    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}
