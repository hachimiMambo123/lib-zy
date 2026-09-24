package com.twd.doccenter.module.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增／编辑菜单入参（需求 M03-013 / M03-014）。
 *
 * <p>字段口径与线上「新增菜单」表单一致：上级菜单、菜单名称、菜单类型、路由路径、
 * 组件路径、权限标识、图标、排序、状态、可见、备注。只有菜单名称必填。
 *
 * <p>不做"菜单必须有路由、按钮不能有路由"这类强约束：线上存在既无路由也无组件的目录节点
 * （例如审批任务），把它设成硬校验会把线上的合法配置挡在门外。类型与路径的搭配在
 * service 里只做「目录 / 菜单必须能定位到页面」这种会影响功能可用性的检查。
 */
@Data
public class MenuSaveRequest {

    /** 上级菜单ID，为空表示顶级节点（parent_id = 0） */
    private Long parentId;

    @NotBlank(message = "请输入菜单名称")
    @Size(max = 128, message = "菜单名称长度不能超过 128 个字符")
    private String menuName;

    /** 菜单类型：1目录 2菜单 3按钮 4接口 */
    @NotNull(message = "请选择菜单类型")
    @Min(value = 1, message = "菜单类型取值不正确")
    @Max(value = 4, message = "菜单类型取值不正确")
    private Integer menuType;

    @Size(max = 255, message = "路由路径长度不能超过 255 个字符")
    private String path;

    @Size(max = 255, message = "组件路径长度不能超过 255 个字符")
    private String component;

    @Size(max = 128, message = "权限标识长度不能超过 128 个字符")
    private String permissionCode;

    @Size(max = 128, message = "图标长度不能超过 128 个字符")
    private String icon;

    /** 排序号，越小越靠前，为空按 0 处理 */
    private Integer sortNo;

    /** 是否可见：1可见 0隐藏，为空按可见处理 */
    private Integer visible;

    /** 状态：1启用 0停用，为空时按启用处理 */
    private Integer status;

    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    private String remark;
}
