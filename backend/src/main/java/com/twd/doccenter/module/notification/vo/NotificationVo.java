package com.twd.doccenter.module.notification.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NotificationVo {
    private Long id;
    private String eventType;
    private String title;
    private String content;
    private Long documentId;
    private Long versionId;
    private Long taskId;
    private boolean read;
    private LocalDateTime createdAt;
}
