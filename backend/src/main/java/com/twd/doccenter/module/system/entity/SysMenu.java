package com.twd.doccenter.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统菜单权限（{@code sys_menu}）。
 *
 * <p>导航、路由、权限标识三个用途共用这一张表：
 * {@code path} 是前端路由路径，{@code component} 是视图路径，{@code permission_code}
 * 既用于前端按钮显隐，也用于后端 {@code @RequiresPermission} 校验。
 */
@Data
@TableName("sys_menu")
public class SysMenu {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父级菜单ID，0 表示根节点 */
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

    /** 排序号，越小越靠前 */
    private Integer sortNo;

    /** 是否可见：1可见 0隐藏 */
    private Integer visible;

    /** 菜单状态：1启用 0停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
