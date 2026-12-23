package com.twd.doccenter.module.notification.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.module.notification.dto.NotificationQuery;
import com.twd.doccenter.module.notification.service.NotificationService;
import com.twd.doccenter.module.notification.vo.NotificationVo;
import com.twd.doccenter.security.LoginUserContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    @GetMapping
    public ApiResponse<PageResult<NotificationVo>> page(@Valid NotificationQuery query) {
        return ApiResponse.success(notificationService.page(query, LoginUserContext.require()));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount() {
        return ApiResponse.success(notificationService.unreadCount(LoginUserContext.require()));
    }

    @PutMapping("/{id}/read")
    public ApiResponse<Void> read(@PathVariable Long id) {
        notificationService.markRead(id, LoginUserContext.require());
        return ApiResponse.success();
    }

    @PutMapping("/read-all")
    public ApiResponse<Void> readAll() {
        notificationService.markAllRead(LoginUserContext.require());
        return ApiResponse.success();
    }

}
