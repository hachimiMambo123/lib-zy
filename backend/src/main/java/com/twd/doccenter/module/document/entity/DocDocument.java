package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档主记录（{@code doc_document}）：一份资料的主数据，文件内容挂在版本上。
 *
 * <p>两个字段决定"谁能看、谁能动"：{@code access_policy}（公开 / 继承分类 / 自定义）决定了
 * 权限规则的取法，{@code confidentiality_level} 与 {@code control_level} 是摘要里的核心信息。
 * {@code version} 是乐观锁字段，更新时必须带版本号并校验影响行数（AGENTS.md 第 6 节）。
 * {@code current_version_id} 与 {@code latest_version_no} 只能与 {@code doc_version.is_current}
 * 在同一事务里更新。
 */
@Data
@TableName("doc_document")
public class DocDocument {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文档编号，全局唯一 */
    private String docNo;

    /** 文档名称 */
    private String docName;

    /** 图号 */
    private String drawingNo;

    /** 父级文档ID，仅用于资料关联 */
    private Long parentDocumentId;

    /** 文档分类ID */
    private Long categoryId;

    /** 归属部门ID */
    private Long deptId;

    /** 文档负责人用户ID */
    private Long ownerUserId;

    /** 文档级版本号规则ID，空表示继承分类默认规则 */
    private Long versionRuleId;

    /** 访问策略：1公开 2继承分类权限 3自定义权限 */
    private Integer accessPolicy;

    /** 关键字，多个关键字可用逗号分隔 */
    private String keywords;

    /** 密级：1普通 2内部 3受限 4机密 */
    private Integer confidentialityLevel;

    /** 受控级别：1非受控 2受控 */
    private Integer controlLevel;

    /** 文档状态：1草稿 2待审核 3已发布 4已作废 5已归档 */
    private Integer status;

    /** 外部使用锁定状态：0未锁定 1已锁定 */
    private Integer lockStatus;

    /** 当前生效版本ID */
    private Long currentVersionId;

    /** 当前版本号，便于列表直接显示 */
    private String latestVersionNo;

    /** 文档生效时间 */
    private LocalDateTime effectiveDate;

    /** 文档失效时间 */
    private LocalDateTime expiryDate;

    /** 来源类型：1内部文件 2外来文件 */
    private Integer sourceType;

    /** 文档描述 */
    private String description;

    /**
     * 乐观锁版本号。
     *
     * <p>{@code @Version} 让 MyBatis-Plus 在 {@code updateById} 时自动带上
     * {@code AND version = ?} 并把版本号 +1：带上读到的版本号去更新，影响行数为 0 就说明
     * 这条文档在本次读和写之间被别人改过，调用方据此报"该文档已被他人修改，请刷新后重试"。
     * 不标这个注解的话 SQL 里没有版本条件，那几处行数校验形同虚设（后写覆盖先写）。
     */
    @Version
    private Long version;

    /** 创建人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
