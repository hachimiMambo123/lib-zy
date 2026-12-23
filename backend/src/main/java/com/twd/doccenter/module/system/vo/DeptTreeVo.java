package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.util.List;

/**
 * 部门树节点（对应系统部门管理左侧部门树）。
 *
 * <p>管理界面与导航不同：这里包含停用部门（否则停用后就再也点不开、改不回来），
 * 前端对停用节点做灰化展示。
 */
@Data
public class DeptTreeVo {

    /** 部门ID */
    private Long id;

    /** 上级部门ID，0 表示根节点 */
    private Long parentId;

    /** 部门名称 */
    private String deptName;

    /** 部门编码 */
    private String deptCode;

    /** 负责人用户ID */
    private Long leaderUserId;

    /** 负责人姓名 */
    private String leaderName;

    /** 排序号 */
    private Integer sortNo;

    /** 状态：1启用 0停用 */
    private Integer status;
    private Long userCount;

    /** 子部门 */
    private List<DeptTreeVo> children;
}
