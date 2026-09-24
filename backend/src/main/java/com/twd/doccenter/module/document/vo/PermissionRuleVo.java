package com.twd.doccenter.module.document.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 权限规则（「当前权限」表格的一行）。
 *
 * <p>七个动作列与线上一致：查看、下载、上传版本、编辑元数据、发布、可审核、作废/归档。
 */
@Data
public class PermissionRuleVo {

    /** 规则ID */
    private Long id;

    /** 目标类型：1分类 2文档 */
    private Integer targetType;

    /** 目标ID */
    private Long targetId;

    /** 目标名称：分类名称或文档名称（主体被删除后为 null，前端展示为"—"） */
    private String targetName;

    /** 目标编码：分类编码或文档编号 */
    private String targetCode;

    /** 主体类型：1角色 2部门 3用户 */
    private Integer subjectType;

    /** 主体ID */
    private Long subjectId;

    /** 主体名称（角色名 / 部门名 / 用户姓名） */
    private String subjectName;

    /** 主体编码（角色编码 / 部门编码 / 登录账号），列表里用于区分同名主体 */
    private String subjectCode;

    /** 是否可查看：1是 0否 */
    private Integer canView;

    /** 是否可下载：1是 0否 */
    private Integer canDownload;

    /** 是否可上传新版本：1是 0否 */
    private Integer canUploadVersion;

    /** 是否可编辑文档元数据：1是 0否 */
    private Integer canEditMeta;

    /** 是否可发布：1是 0否 */
    private Integer canPublish;

    /** 是否可审核：1是 0否 */
    private Integer canApprove;

    /** 是否可作废/归档：1是 0否 */
    private Integer canVoid;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
