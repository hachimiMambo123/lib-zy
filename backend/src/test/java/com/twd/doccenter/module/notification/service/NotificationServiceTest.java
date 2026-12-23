package com.twd.doccenter.module.notification.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.entity.DocVersion;
import com.twd.doccenter.module.document.service.DocumentAccessService;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.notification.entity.SysNotification;
import com.twd.doccenter.module.notification.mapper.NotificationMapper;
import com.twd.doccenter.module.notification.dto.NotificationQuery;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.module.system.service.MenuService;
import com.twd.doccenter.module.workflow.entity.WorkflowBusinessRecord;
import com.twd.doccenter.security.LoginUser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NotificationServiceTest {

    @Test
    void submissionNotifiesVisibleCandidatesAndFallsBackToEnabledAdmins() {
        NotificationMapper notifications = mock(NotificationMapper.class);
        SysUserMapper users = mock(SysUserMapper.class);
        DocumentAccessService access = mock(DocumentAccessService.class);
        MenuService menus = mock(MenuService.class);
        NotificationService service = new NotificationService(notifications, users, access, menus);
        DocDocument document = document();
        DocVersion version = version();
        LoginUser starter = new LoginUser();
        starter.setUserId(9L);
        starter.setRealName("提交人");

        SysUser candidate = user(2L, false);
        when(access.resolveActions(eq(document), any(LoginUser.class))).thenReturn(access(true));
        when(menus.loadUserMenus(any(LoginUser.class))).thenReturn(List.of());
        when(menus.extractPermissionCodes(anyList())).thenReturn(java.util.Set.of(
                "doc:document:view", "workflow:task:view", "workflow:instance:approve"));
        service.approvalSubmitted(document, version, 44L, "送审说明", List.of(candidate), starter);

        var captor = org.mockito.ArgumentCaptor.forClass(SysNotification.class);
        verify(notifications).insertOnce(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getRecipientUserId()).isEqualTo(2L);
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getEventType())
                .isEqualTo(NotificationService.APPROVAL_SUBMITTED);
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getTaskId()).isEqualTo(44L);
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getContent()).contains("送审说明");
        verifyNoInteractions(users);
    }

    @Test
    void inaccessibleCandidatesFallBackToVisibleEnabledAdmins() {
        NotificationMapper notifications = mock(NotificationMapper.class);
        SysUserMapper users = mock(SysUserMapper.class);
        DocumentAccessService access = mock(DocumentAccessService.class);
        MenuService menus = mock(MenuService.class);
        NotificationService service = new NotificationService(notifications, users, access, menus);
        DocDocument document = document();
        SysUser candidate = user(2L, false);
        SysUser admin = user(1L, true);
        when(access.resolveActions(eq(document), any(LoginUser.class)))
                .thenReturn(access(false), access(true));
        when(menus.loadUserMenus(any(LoginUser.class))).thenReturn(List.of());
        when(menus.extractPermissionCodes(anyList())).thenReturn(java.util.Set.of(
                "doc:document:view", "workflow:task:view", "workflow:instance:approve"));
        when(users.selectList(any(Wrapper.class))).thenReturn(List.of(admin));

        LoginUser starter = new LoginUser();
        starter.setUserId(9L);
        starter.setUsername("starter");
        DocVersion version = version();
        service.approvalSubmitted(document, version, 44L, null, List.of(candidate), starter);

        var captor = org.mockito.ArgumentCaptor.forClass(SysNotification.class);
        verify(notifications).insertOnce(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getRecipientUserId()).isEqualTo(1L);
    }

    @Test
    void decisionNotifiesStarterWithOpinion() {
        NotificationMapper notifications = mock(NotificationMapper.class);
        SysUserMapper users = mock(SysUserMapper.class);
        DocumentAccessService access = mock(DocumentAccessService.class);
        MenuService menus = mock(MenuService.class);
        NotificationService service = new NotificationService(notifications, users, access, menus);
        DocDocument document = document();
        SysUser starter = user(9L, false);
        when(users.selectById(9L)).thenReturn(starter);
        when(access.resolveActions(eq(document), any(LoginUser.class))).thenReturn(access(true));
        when(menus.loadUserMenus(any(LoginUser.class))).thenReturn(List.of());
        when(menus.extractPermissionCodes(anyList())).thenReturn(java.util.Set.of("doc:document:view"));
        WorkflowBusinessRecord record = new WorkflowBusinessRecord();
        record.setId(31L);
        record.setCreatedBy(9L);
        LoginUser actor = new LoginUser();
        actor.setUserId(2L);
        actor.setUsername("reviewer");
        actor.setRealName("审核人");

        service.approvalDecided(record, document, version(), 44L, false, "图纸尺寸不符", actor);

        var captor = org.mockito.ArgumentCaptor.forClass(SysNotification.class);
        verify(notifications).insertOnce(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getRecipientUserId()).isEqualTo(9L);
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getContent())
                .contains("审核人", "图纸尺寸不符");
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getEventType())
                .isEqualTo(NotificationService.APPROVAL_DECIDED);
    }

    @Test
    void publicationNotifiesOnlyUsersWithDocumentAndMenuVisibility() {
        NotificationMapper notifications = mock(NotificationMapper.class);
        SysUserMapper users = mock(SysUserMapper.class);
        DocumentAccessService access = mock(DocumentAccessService.class);
        MenuService menus = mock(MenuService.class);
        NotificationService service = new NotificationService(notifications, users, access, menus);
        DocDocument document = document();
        SysUser visible = user(2L, false);
        SysUser noMenuAccess = user(3L, false);
        when(users.selectList(any(Wrapper.class))).thenReturn(List.of(visible, noMenuAccess));
        when(menus.loadUserMenus(any(LoginUser.class))).thenReturn(List.of());
        when(menus.extractPermissionCodes(anyList()))
                .thenReturn(java.util.Set.of("doc:document:view"), java.util.Set.of());
        when(access.resolveActions(eq(document), any(LoginUser.class))).thenReturn(access(true), access(true));
        LoginUser publisher = new LoginUser();
        publisher.setUserId(1L);

        service.documentPublished(document, version(), publisher);

        var captor = org.mockito.ArgumentCaptor.forClass(SysNotification.class);
        verify(notifications).insertOnce(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getRecipientUserId()).isEqualTo(2L);
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getEventType())
                .isEqualTo(NotificationService.DOCUMENT_PUBLISHED);
    }

    @Test
    void usersWithoutDocumentMenuCannotReadOrMarkNotifications() {
        NotificationMapper notifications = mock(NotificationMapper.class);
        NotificationService service = new NotificationService(notifications, mock(SysUserMapper.class),
                mock(DocumentAccessService.class), mock(MenuService.class));
        LoginUser reader = new LoginUser();
        reader.setUserId(5L);
        org.assertj.core.api.Assertions.assertThat(service.page(new NotificationQuery(), reader).getTotal()).isZero();
        org.assertj.core.api.Assertions.assertThat(service.unreadCount(reader)).isZero();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.markRead(1L, reader))
                .isInstanceOf(com.twd.doccenter.common.exception.BizException.class);
        service.markAllRead(reader);
        verifyNoInteractions(notifications);
    }

    private DocDocument document() {
        DocDocument value = new DocDocument();
        value.setId(7L);
        value.setDocName("测试文档");
        return value;
    }

    private DocVersion version() {
        DocVersion value = new DocVersion();
        value.setId(8L);
        value.setVersionNo("1.0");
        return value;
    }

    private SysUser user(long id, boolean admin) {
        SysUser value = new SysUser();
        value.setId(id);
        value.setUsername("user" + id);
        value.setRealName("用户" + id);
        value.setStatus(1);
        value.setIsAdmin(admin ? 1 : 0);
        return value;
    }

    private DocumentAccessVo access(boolean canView) {
        DocumentAccessVo value = new DocumentAccessVo();
        value.setCanView(canView);
        value.setCanApprove(canView);
        return value;
    }
}
