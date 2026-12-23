package com.twd.doccenter.module.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AccountCheckScheduler {
    private final AccountCheckService accountCheckService;

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Shanghai")
    public void checkAccounts() {
        try {
            accountCheckService.scan();
        } catch (Exception exception) {
            log.error("异常账号检查失败，通知事务已回滚；请核查通知表升级及数据库连接，下一次启动或每日任务将重试", exception);
        }
    }
}
