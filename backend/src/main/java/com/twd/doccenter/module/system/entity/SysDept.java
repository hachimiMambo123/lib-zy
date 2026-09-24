package com.twd.doccenter.module.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统部门（{@code sys_dept}）。
 *
 * <p>自关联树结构，{@code parent_id = 0} 是根节点。登录态只带 {@code deptId}，
 * 部门名称在个人中心与后续的用户管理里按需查询。
 */
@Data
@TableName("sys_dept")
public class SysDept {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父部门ID，0 表示根节点 */
    private Long parentId;

    /** 部门名称 */
    private String deptName;

    /** 部门编码 */
    private String deptCode;

    /** 部门负责人用户ID */
    private Long leaderUserId;

    /** 排序号，越小越靠前 */
    private Integer sortNo;

    /** 部门状态：1启用 0停用 */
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
