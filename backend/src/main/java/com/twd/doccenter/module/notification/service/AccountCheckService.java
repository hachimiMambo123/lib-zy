package com.twd.doccenter.module.notification.service;

import com.twd.doccenter.module.notification.entity.SysNotification;
import com.twd.doccenter.module.notification.mapper.NotificationMapper;
import com.twd.doccenter.module.system.mapper.AccountCheckMapper;
import com.twd.doccenter.module.system.service.AccountCheckRules;
import com.twd.doccenter.module.system.vo.AccountCheckRoleVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccountCheckService {
    public static final String EVENT_TYPE = "ACCOUNT_CHECK";
    private static final int BATCH_SIZE = 200;
    private static final int MAX_CONTENT_LENGTH = 12000;
    private final AccountCheckMapper accountMapper;
    private final NotificationMapper notificationMapper;

    @Transactional(rollbackFor = Exception.class)
    public void scan() {
        scanAt(LocalDateTime.now(ZoneId.of("Asia/Shanghai")));
    }

    void scanAt(LocalDateTime now) {
        // Lock recipients in ID order to serialize concurrent startup/daily checks across instances.
        // Read the daily marker with a current locking read, so waiting transactions see committed results.
        List<Long> admins = accountMapper.selectEnabledAdminIds();
        if (admins.isEmpty()) return;
        String eventPrefix = EVENT_TYPE + ":" + now.toLocalDate() + ":";
        var notified = notificationMapper.selectAccountCheckRecipientIds(eventPrefix + "1", admins);
        admins = admins.stream().filter(id -> !notified.contains(id)).toList();
        if (admins.isEmpty()) return;
        String header = "检查时间：" + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                + "（北京时间）。以下为检查时的账号快照，请到用户管理核查。\n";
        List<String> parts = new ArrayList<>();
        StringBuilder content = new StringBuilder(header);
        int abnormalCount = 0;
        long afterId = 0;
        while (true) {
            var users = accountMapper.selectAccountsAfter(afterId, BATCH_SIZE);
            if (users.isEmpty()) break;
            var rolesByUser = accountMapper.selectEnabledRoles(users.stream().map(user -> user.getId()).toList())
                    .stream().collect(Collectors.groupingBy(AccountCheckRoleVo::getUserId));
            for (var user : users) {
                var reasons = AccountCheckRules.reasons(user, rolesByUser.getOrDefault(user.getId(), List.of()), now);
                if (reasons.isEmpty()) continue;
                abnormalCount++;
                String line = "账号：" + AccountCheckRules.oneLine(user.getUsername())
                        + "；姓名：" + AccountCheckRules.oneLine(user.getRealName()) + "；ID=" + user.getId()
                        + "；" + String.join("；", reasons) + "\n";
                if (content.length() + line.length() > MAX_CONTENT_LENGTH) {
                    parts.add(content.toString());
                    content = new StringBuilder(header);
                }
                content.append(line);
            }
            afterId = users.getLast().getId();
        }
        if (abnormalCount == 0) return;
        parts.add(content.toString());
        for (Long adminId : admins) {
            for (int index = 0; index < parts.size(); index++) {
                var row = new SysNotification();
                row.setRecipientUserId(adminId);
                row.setEventKey(eventPrefix + (index + 1));
                row.setEventType(EVENT_TYPE);
                row.setTitle("异常账号检查：共" + abnormalCount + "个账号"
                        + (parts.size() > 1 ? "（" + (index + 1) + "/" + parts.size() + "）" : ""));
                row.setContent(parts.get(index));
                notificationMapper.insertOnce(row);
            }
        }
    }
}
