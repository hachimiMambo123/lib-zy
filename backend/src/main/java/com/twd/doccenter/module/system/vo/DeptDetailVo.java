package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 部门详情（对应系统部门管理右侧信息区：部门编码、上级部门、负责人、排序、状态、更新时间、备注）。
 */
@Data
public class DeptDetailVo {

    /** 部门ID */
    private Long id;

    /** 上级部门ID，0 表示根节点 */
    private Long parentId;

    /** 上级部门名称；顶级部门时为空 */
    private String parentName;

    /** 部门名称 */
    private String deptName;

    /** 部门编码 */
    private String deptCode;

    /** 负责人用户ID */
    private Long leaderUserId;

    /** 负责人「姓名 / 账号」，与页面展示口径一致 */
    private String leaderName;

    /** 排序号 */
    private Integer sortNo;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
