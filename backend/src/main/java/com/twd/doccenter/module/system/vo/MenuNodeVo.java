package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 菜单节点（对应的线上菜单管理列表与「新增／编辑菜单」抽屉字段）。
 *
 * <p>与导航用的 {@code MenuTreeVo} 区别：这里包含备注与创建时间，且**包含停用菜单**——
 * 管理界面要能看见并改回停用节点；导航树只下发启用节点。
 */
@Data
public class MenuNodeVo {

    /** 菜单ID */
    private Long id;

    /** 上级菜单ID，0 表示根节点 */
    private Long parentId;

    /** 菜单或按钮名称 */
    private String menuName;

    /** 菜单类型：1目录 2菜单 3按钮 4接口 */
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

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 子节点 */
    private List<MenuNodeVo> children;
}
