package com.twd.doccenter.module.notification.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.entity.DocVersion;
import com.twd.doccenter.module.document.service.DocumentAccessService;
import com.twd.doccenter.module.notification.dto.NotificationQuery;
import com.twd.doccenter.module.notification.entity.SysNotification;
import com.twd.doccenter.module.notification.mapper.NotificationMapper;
import com.twd.doccenter.module.notification.vo.NotificationVo;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.module.system.service.MenuService;
import com.twd.doccenter.module.workflow.entity.WorkflowBusinessRecord;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    public static final String APPROVAL_SUBMITTED = "APPROVAL_SUBMITTED";
    public static final String APPROVAL_DECIDED = "APPROVAL_DECIDED";
    public static final String DOCUMENT_PUBLISHED = "DOCUMENT_PUBLISHED";

    private final NotificationMapper notificationMapper;
    private final SysUserMapper userMapper;
    private final DocumentAccessService documentAccessService;
    private final MenuService menuService;

    public void approvalSubmitted(DocDocument document, DocVersion version, Long taskId, String reason,
                                  List<SysUser> approvers, LoginUser starter) {
        List<SysUser> recipients = approvers.stream()
                .filter(user -> isVisible(document, user) && canReviewTasks(user)
                        && Boolean.TRUE.equals(documentAccessService.resolveActions(document, loginUser(user)).getCanApprove()))
                .toList();
        if (recipients.isEmpty()) {
            recipients = userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                            .eq(SysUser::getStatus, EnableStatus.ENABLED)
                            .eq(SysUser::getIsAdmin, 1))
                    .stream().filter(user -> isVisible(document, user)).toList();
        }
        String title = title("待处理审批：" + document.getDocName() + " " + version.getVersionNo());
        String content = "发起人：" + displayName(starter) + (reason == null ? "" : "；申请说明：" + reason);
        createFor(recipients, "SUBMIT:" + taskId, APPROVAL_SUBMITTED, title, content,
                document, version, taskId, starter.getUserId());
    }

    public void approvalDecided(WorkflowBusinessRecord record, DocDocument document, DocVersion version,
                                Long taskId, boolean approved, String opinion, LoginUser actor) {
        SysUser recipient = userMapper.selectById(record.getCreatedBy());
        if (recipient == null || !Objects.equals(recipient.getStatus(), EnableStatus.ENABLED)
                || !isVisible(document, recipient)) {
            return;
        }
        String decision = approved ? "审批通过" : "审批驳回";
        String title = title(decision + "：" + document.getDocName() + " " + version.getVersionNo());
        String content = "处理人：" + displayName(actor) + (opinion == null ? "" : "；审批意见：" + opinion);
        createFor(List.of(recipient), "DECISION:" + record.getId(), APPROVAL_DECIDED, title, content,
                document, version, taskId, actor.getUserId());
    }

    public void documentPublished(DocDocument document, DocVersion version, LoginUser actor) {
        List<SysUser> recipients = userMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getStatus, EnableStatus.ENABLED))
                .stream().filter(user -> isVisible(document, user)).toList();
        String title = title("文档已发布：" + document.getDocName() + " " + version.getVersionNo());
        createFor(recipients, "PUBLISH:" + version.getId(), DOCUMENT_PUBLISHED, title,
                "文档「" + document.getDocName() + "」的新版本 " + version.getVersionNo() + " 已发布。",
                document, version, null, actor.getUserId());
    }

    public PageResult<NotificationVo> page(NotificationQuery query, LoginUser user) {
        if (!canReadDocuments(user)) return PageResult.empty(query.getPageNum(), query.getPageSize());
        var result = notificationMapper.selectVisiblePage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<SysNotification>(query.getPageNum(), query.getPageSize()),
                documentAccessService.buildFilter(user), canReviewTasks(user), Boolean.TRUE.equals(query.getUnreadOnly()));
        return PageResult.of(result.getRecords().stream().map(this::toVo).toList(),
                result.getTotal(), query.getPageNum(), query.getPageSize());
    }

    public long unreadCount(LoginUser user) {
        return canReadDocuments(user) ? notificationMapper.countVisibleUnread(
                documentAccessService.buildFilter(user), canReviewTasks(user)) : 0L;
    }

    @Transactional
    public void markRead(Long id, LoginUser user) {
        if (!canReadDocuments(user)) throw new BizException(ResultCode.NOT_FOUND, "通知不存在或无权查看");
        var access = documentAccessService.buildFilter(user);
        SysNotification item = notificationMapper.selectVisible(id, access, canReviewTasks(user));
        if (item == null) throw new BizException(ResultCode.NOT_FOUND, "通知不存在或无权查看");
        notificationMapper.markVisibleRead(id, access, canReviewTasks(user));
    }

    @Transactional
    public void markAllRead(LoginUser user) {
        if (canReadDocuments(user)) {
            notificationMapper.markVisibleRead(null, documentAccessService.buildFilter(user), canReviewTasks(user));
        }
    }

    private boolean isVisible(DocDocument document, SysUser user) {
        LoginUser loginUser = loginUser(user);
        return canReadDocuments(loginUser)
                && Boolean.TRUE.equals(documentAccessService.resolveActions(document, loginUser).getCanView());
    }

    private LoginUser loginUser(SysUser user) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setRealName(user.getRealName());
        loginUser.setDeptId(user.getDeptId());
        loginUser.setAdmin(Objects.equals(user.getIsAdmin(), 1));
        loginUser.setPermissions(menuService.extractPermissionCodes(menuService.loadUserMenus(loginUser)));
        return loginUser;
    }

    private boolean canReadDocuments(LoginUser user) {
        return user.isAdmin() || user.getPermissions().contains("doc:document:view");
    }

    private boolean canReviewTasks(SysUser user) {
        return canReviewTasks(loginUser(user));
    }

    private boolean canReviewTasks(LoginUser user) {
        if (user.isAdmin()) return true;
        var permissions = user.getPermissions();
        return permissions.contains("workflow:task:view")
                && (permissions.contains("workflow:instance:approve")
                || permissions.contains("workflow:instance:reject"));
    }

    private void createFor(List<SysUser> recipients, String eventKey, String eventType, String title, String content,
                           DocDocument document, DocVersion version, Long taskId, Long actorId) {
        Set<Long> recipientIds = recipients.stream().map(SysUser::getId)
                .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        for (Long recipientId : recipientIds) {
            SysNotification row = new SysNotification();
            row.setRecipientUserId(recipientId);
            row.setEventKey(eventKey);
            row.setEventType(eventType);
            row.setTitle(title);
            row.setContent(content);
            row.setDocumentId(document.getId());
            row.setVersionId(version.getId());
            row.setTaskId(taskId);
            row.setCreatedBy(actorId);
            notificationMapper.insertOnce(row);
        }
    }

    private NotificationVo toVo(SysNotification row) {
        NotificationVo vo = new NotificationVo();
        vo.setId(row.getId());
        vo.setEventType(row.getEventType());
        vo.setTitle(row.getTitle());
        vo.setContent(row.getContent());
        vo.setDocumentId(row.getDocumentId());
        vo.setVersionId(row.getVersionId());
        vo.setTaskId(row.getTaskId());
        vo.setRead(row.getReadAt() != null);
        vo.setCreatedAt(row.getCreatedAt());
        return vo;
    }

    private String displayName(LoginUser user) {
        return user.getRealName() == null || user.getRealName().isBlank() ? user.getUsername() : user.getRealName();
    }

    private String title(String value) {
        return value.length() <= 200 ? value : value.substring(0, 200);
    }
}
