package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档权限规则（{@code doc_permission_rule}）：谁（角色 / 部门 / 用户）能对
 * 哪个对象（分类 / 文档）做哪些动作。
 *
 * <p>唯一索引 {@code (target_type, target_id, subject_type, subject_id)} 保证"同一对象上的同一个主体"
 * 只有一条规则，重复添加靠数据库兜底；文档级规则与分类级规则同时存在时以文档级优先，
 * 判定逻辑在模块六落地。
 */
@Data
@TableName("doc_permission_rule")
public class DocPermissionRule {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 目标类型：1分类 2文档 */
    private Integer targetType;

    /** 目标ID，分类ID或文档ID */
    private Long targetId;

    /** 主体类型：1角色 2部门 3用户 */
    private Integer subjectType;

    /** 主体ID，角色ID/部门ID/用户ID */
    private Long subjectId;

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

    /** 创建人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
