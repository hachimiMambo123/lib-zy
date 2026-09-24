package com.twd.doccenter.module.document.dto;

import lombok.Data;

import java.util.List;

/**
 * 文档可见性的查询上下文（服务端算出来的一组过滤条件，交给 mapper 拼进 SQL）。
 *
 * <p>三层控制里的前两层在这里体现：
 * <ul>
 *   <li><b>部门数据范围</b>：{@code allDepts} 为真表示角色里有一条"全部数据"，
 *       否则用 {@code deptIds} 限制（本人数据范围转成"负责人或创建人是自己"）；</li>
 *   <li><b>文档访问策略</b>：公开的只要在数据范围内就可见；继承分类与自定义的还要
 *       分类级 / 文档级权限规则里有一条授予"查看"。</li>
 * </ul>
 * 第三层（菜单范围 / 权限标识）由 {@code @RequiresPermission} 在接口层把关。
 */
@Data
public class DocumentAccessFilter {

    /** 系统超管：不加任何限制 */
    private boolean admin;

    /** 数据范围为"全部数据" */
    private boolean allDepts;

    /** 只按本人过滤（数据范围为"本人数据"时使用） */
    private boolean selfOnly;

    /** 当前用户ID（本人数据范围、用户主体规则用） */
    private Long userId;

    /** 可见部门集合（本部门 / 本部门及下级 / 自定义部门） */
    private List<Long> deptIds;

    /** 当前用户的角色ID集合（角色主体规则用） */
    private List<Long> roleIds;
}
