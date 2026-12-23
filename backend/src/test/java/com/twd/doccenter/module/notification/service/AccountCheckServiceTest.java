package com.twd.doccenter.module.notification.service;

import com.twd.doccenter.module.notification.entity.SysNotification;
import com.twd.doccenter.module.notification.mapper.NotificationMapper;
import com.twd.doccenter.module.system.mapper.AccountCheckMapper;
import com.twd.doccenter.module.system.vo.AccountCheckUserVo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AccountCheckServiceTest {
    private final AccountCheckMapper accounts = mock(AccountCheckMapper.class);
    private final NotificationMapper notifications = mock(NotificationMapper.class);
    private final AccountCheckService service = new AccountCheckService(accounts, notifications);
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 20, 9, 0);

    @Test
    void remindersContainAllReasonsWithoutContactValuesAndNoDocumentReference() {
        when(accounts.selectEnabledAdminIds()).thenReturn(List.of(1L, 2L));
        when(accounts.selectAccountsAfter(0, 200)).thenReturn(List.of(user(5)));
        service.scanAt(now);
        var capture = ArgumentCaptor.forClass(SysNotification.class);
        verify(notifications, times(2)).insertOnce(capture.capture());
        assertThat(capture.getAllValues()).extracting(SysNotification::getRecipientUserId).containsExactly(1L, 2L);
        for (var row : capture.getAllValues()) {
            assertThat(row.getEventKey()).isEqualTo("ACCOUNT_CHECK:2026-12-20:1");
            assertThat(row.getContent()).contains("长期未登录", "资料不完整", "没有有效", "ID=5", "北京时间");
            assertThat(row.getDocumentId()).isNull();
            assertThat(row.getVersionId()).isNull();
            assertThat(row.getCreatedBy()).isNull();
        }
    }

    @Test
    void dailyMarkerSkipsAlreadyNotifiedAdminsWithoutRescanning() {
        when(accounts.selectEnabledAdminIds()).thenReturn(List.of(1L));
        when(notifications.selectAccountCheckRecipientIds("ACCOUNT_CHECK:2026-12-20:1", List.of(1L))).thenReturn(List.of(1L));
        service.scanAt(now);
        verify(accounts, never()).selectAccountsAfter(anyLong(), anyInt());
        verify(notifications, never()).insertOnce(any());
    }

    @Test
    void noRecipientsOrNoAbnormalAccountsDoNotCreateEmptyNotifications() {
        service.scanAt(now);
        verify(accounts, never()).selectAccountsAfter(anyLong(), anyInt());
        when(accounts.selectEnabledAdminIds()).thenReturn(List.of(1L));
        var disabled = user(5);
        disabled.setStatus(0);
        when(accounts.selectAccountsAfter(0, 200)).thenReturn(List.of(disabled));
        service.scanAt(now);
        verify(notifications, never()).insertOnce(any());
    }

    @Test
    void longResultsSplitWithoutDroppingAccountsAndUseCursorBatches() {
        when(accounts.selectEnabledAdminIds()).thenReturn(List.of(1L));
        List<AccountCheckUserVo> batch = new ArrayList<>();
        for (int i = 1; i <= 200; i++) batch.add(user(i));
        when(accounts.selectAccountsAfter(0, 200)).thenReturn(batch);
        when(accounts.selectAccountsAfter(200, 200)).thenReturn(List.of(user(201)));
        service.scanAt(now);
        var capture = ArgumentCaptor.forClass(SysNotification.class);
        verify(notifications, atLeast(2)).insertOnce(capture.capture());
        String combined = capture.getAllValues().stream().map(SysNotification::getContent).reduce("", String::concat);
        for (int i = 1; i <= 201; i++) assertThat(combined).contains("ID=" + i + "；");
        assertThat(capture.getAllValues()).allSatisfy(row -> {
            assertThat(row.getContent().length()).isLessThanOrEqualTo(12000);
            assertThat(row.getTitle()).contains("201个");
        });
        assertThat(capture.getAllValues()).extracting(SysNotification::getEventKey).doesNotHaveDuplicates();
        verify(accounts).selectAccountsAfter(201, 200);
    }

    @Test
    void persistenceFailurePropagatesToTransactionBoundary() {
        when(accounts.selectEnabledAdminIds()).thenReturn(List.of(1L));
        when(accounts.selectAccountsAfter(0, 200)).thenReturn(List.of(user(5)));
        when(notifications.insertOnce(any())).thenThrow(new IllegalStateException("database unavailable"));
        assertThatThrownBy(() -> service.scanAt(now)).isInstanceOf(IllegalStateException.class);
    }

    private AccountCheckUserVo user(long id) {
        var user = new AccountCheckUserVo();
        user.setId(id);
        user.setUsername("user" + id);
        user.setStatus(1);
        user.setCreatedAt(now.minusDays(90));
        return user;
    }
}
