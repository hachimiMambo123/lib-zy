package com.twd.doccenter.module.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_notification")
public class SysNotification {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long recipientUserId;
    private String eventKey;
    private String eventType;
    private String title;
    private String content;
    private Long documentId;
    private Long versionId;
    private Long taskId;
    private Long createdBy;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
