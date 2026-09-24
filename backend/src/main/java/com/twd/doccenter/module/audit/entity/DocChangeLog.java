package com.twd.doccenter.module.audit.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档变更日志（{@code doc_change_log}）：记录文档生命周期里的重要变化，
 * 含变更摘要与变更前后的 JSON 快照，用于还原"这份文档当时是什么样"。
 *
 * <p>只插入、不更新不删除。写入方是真正执行动作的模块：模块五写新建 / 改元数据 / 上传版本 /
 * 发布 / 作废 / 回滚，模块七写提交审核与审批结果。
 */
@Data
@TableName("doc_change_log")
public class DocChangeLog {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文档ID */
    private Long documentId;

    /** 版本ID，可为空 */
    private Long versionId;

    /** 变更类型，如 CREATE_DOC、UPLOAD_VERSION、PUBLISH */
    private String changeType;

    /** 变更前数据快照JSON */
    private String beforeJson;

    /** 变更后数据快照JSON */
    private String afterJson;

    /** 变更说明 */
    private String changeSummary;

    /** 操作人用户ID */
    private Long operatorUserId;

    /** 操作人姓名 */
    private String operatorName;

    /** 变更时间（数据库默认值维护） */
    private LocalDateTime createdAt;
}
