package com.twd.doccenter.module.audit.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档访问日志（{@code doc_access_log}）。
 *
 * <p>记录"谁在什么时候以什么方式访问了哪份文档的哪个版本"：查看详情、在线预览、
 * 下载原件、下载受控件、查看历史版本（{@code access_type} 1–5，见 {@code DocAccessType}）。
 * 只插入、不更新不删除。
 *
 * <p>{@code document_id} 不可为空：只有挂在文档版本上的文件才谈得上"访问留痕"，
 * 通用上传产生的临时文件（还没关联到版本）不写本表。
 */
@Data
@TableName("doc_access_log")
public class DocAccessLog {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文档ID */
    private Long documentId;

    /** 版本ID，可为空，表示访问的是文档主信息 */
    private Long versionId;

    /** 访问类型：1查看详情 2在线预览 3下载原件 4下载受控件 5查看历史版本 */
    private Integer accessType;

    /** 操作人用户ID */
    private Long operatorUserId;

    /** 操作人姓名 */
    private String operatorName;

    /** 客户端IP地址 */
    private String ip;

    /** 访问结果：1成功 0失败 */
    private Integer resultStatus;

    /** 失败原因 */
    private String failReason;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;
}
