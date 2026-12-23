package com.twd.doccenter.module.notification.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class NotificationQuery {
    @Min(1)
    @Max(1000000)
    private long pageNum = 1;
    @Min(1)
    @Max(100)
    private long pageSize = 20;
    private Boolean unreadOnly;
}
