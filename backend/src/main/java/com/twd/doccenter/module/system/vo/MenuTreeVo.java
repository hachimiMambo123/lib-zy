package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.util.List;

/**
 * 菜单树节点，字段与 {@code sys_menu} 列对齐，前端 {@code MenuTreeItem} 按同一口径解析。
 *
 * <p>只承载导航需要的节点（目录与菜单）；按钮、接口类节点不带 path/component，
 * 不参与导航渲染，其权限标识通过登录用户的权限集合下发。
 */
@Data
public class MenuTreeVo {

    /** 主键ID */
    private Long id;

    /** 父级菜单ID，0 表示根节点 */
    private Long parentId;

    /** 菜单或按钮名称 */
    private String menuName;

    /** 菜单类型：1目录 2菜单 */
    private Integer menuType;

    /** 前端路由路径 */
    private String path;

    /** 前端组件路径 */
    private String component;

    /** 权限标识编码 */
    private String permissionCode;

    /** 图标 */
    private String icon;

    /** 排序号 */
    private Integer sortNo;

    /** 是否可见：1可见 0隐藏 */
    private Integer visible;

    /** 菜单状态：1启用 0停用 */
    private Integer status;

    /** 子节点 */
    private List<MenuTreeVo> children;
}
