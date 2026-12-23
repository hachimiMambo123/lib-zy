package com.twd.doccenter.module.notification;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.twd.doccenter.config.MybatisPlusConfig;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import com.twd.doccenter.module.notification.entity.SysNotification;
import com.twd.doccenter.module.notification.mapper.NotificationMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Only runs against a disposable MySQL instance, never the application's configured database. */
@EnabledIfEnvironmentVariable(named = "TWD_NOTIFICATION_DB_TEST", matches = "true")
class NotificationMapperTest {
    private static final String BASE_URL = "jdbc:mysql://127.0.0.1:" + System.getenv().getOrDefault("TWD_NOTIFICATION_DB_PORT", "13307") + "/";
    private static final String OPTIONS = "?allowPublicKeyRetrieval=true&useSSL=false";
    private static final String URL = BASE_URL + "doc_center_notifications_test" + OPTIONS;
    private static SqlSessionFactory factory;
    private SqlSession session;
    private NotificationMapper mapper;

    @BeforeAll
    static void initialize() throws Exception {
        try (var connection = DriverManager.getConnection(BASE_URL + OPTIONS, "root", "");
             var sql = connection.createStatement()) {
            try (var result = sql.executeQuery("SELECT @@datadir")) {
                result.next();
                assertThat(result.getString(1)).contains("codex-notification-mysql-");
            }
            sql.execute("CREATE DATABASE IF NOT EXISTS doc_center_notifications_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
            sql.execute("USE doc_center_notifications_test");
            String schema = Files.readString(Path.of("../企业图文档管理系统/doc_center.sql"));
            for (String table : List.of("sys_user", "sys_dept", "sys_role", "sys_user_role", "doc_document", "doc_permission_rule")) {
                var match = Pattern.compile("CREATE TABLE `" + table + "`[\\s\\S]*?;").matcher(schema);
                assertThat(match.find()).isTrue();
                sql.execute("DROP TABLE IF EXISTS " + table);
                sql.execute(match.group());
            }
            String migration = Files.readString(Path.of("../scripts/upgrade-notifications.sql"));
            sql.execute("DROP TABLE IF EXISTS sys_notification");
            // Reproduce the old NOT NULL schema, including an already-read historical notification.
            sql.execute(migration.replace("bigint NULL DEFAULT NULL COMMENT '关联文档ID", "bigint NOT NULL COMMENT '关联文档ID")
                    .replace("bigint NULL DEFAULT NULL COMMENT '关联版本ID", "bigint NOT NULL COMMENT '关联版本ID"));
            sql.executeUpdate("INSERT INTO sys_notification (id,recipient_user_id,event_key,event_type,title,document_id,version_id,read_at) VALUES (999,5,'PUBLISH:OLD','DOCUMENT_PUBLISHED','历史通知',7,9,'2026-12-19 09:00:00')");
            sql.execute(migration);
            sql.execute(migration); // Existing databases can safely repeat the upgrade.
            String accountMigration = Files.readString(Path.of("../scripts/upgrade-account-check-notifications.sql"));
            sql.execute(accountMigration);
            sql.execute(accountMigration);
            try (var result = sql.executeQuery("SELECT document_id,version_id,read_at FROM sys_notification WHERE id=999")) {
                assertThat(result.next()).isTrue();
                assertThat(result.getLong(1)).isEqualTo(7);
                assertThat(result.getLong(2)).isEqualTo(9);
                assertThat(result.getString(3)).startsWith("2026-12-19 09:00:00");
            }
        }
        var config = new MybatisConfiguration();
        config.setMapUnderscoreToCamelCase(true);
        config.setCacheEnabled(false);
        var source = new UnpooledDataSource("com.mysql.cj.jdbc.Driver", URL, "root", "");
        source.setAutoCommit(false);
        config.setEnvironment(new Environment("notification-test", new org.mybatis.spring.transaction.SpringManagedTransactionFactory(), source));
        config.addInterceptor(new MybatisPlusConfig().mybatisPlusInterceptor());
        for (String file : List.of("mapper/document/DocDocumentMapper.xml", "mapper/notification/NotificationMapper.xml", "mapper/system/AccountCheckMapper.xml")) {
            try (var stream = NotificationMapperTest.class.getClassLoader().getResourceAsStream(file)) {
                new XMLMapperBuilder(stream, config, file, config.getSqlFragments()).parse();
            }
        }
        factory = new MybatisSqlSessionFactoryBuilder().build(config);
    }

    @BeforeEach
    void seed() throws Exception {
        try (var connection = DriverManager.getConnection(URL, "root", ""); var sql = connection.createStatement()) {
            sql.executeUpdate("DELETE FROM sys_notification");
            sql.executeUpdate("DELETE FROM sys_user_role");
            sql.executeUpdate("DELETE FROM sys_role");
            sql.executeUpdate("DELETE FROM sys_dept");
            sql.executeUpdate("DELETE FROM sys_user");
            sql.executeUpdate("INSERT INTO sys_user (id,username,password,real_name,status,is_admin) VALUES (5,'admin5','unused','管理员',1,1),(6,'user6','unused','普通用户',1,0)");
            sql.executeUpdate("DELETE FROM doc_permission_rule");
            sql.executeUpdate("DELETE FROM doc_document");
            sql.executeUpdate("INSERT INTO doc_document (id,doc_no,doc_name,category_id,dept_id,owner_user_id,access_policy) VALUES (7,'N7','公开文档',2,10,5,1),(8,'N8','受限文档',2,20,6,3)");
            sql.executeUpdate("INSERT INTO doc_permission_rule (target_type,target_id,subject_type,subject_id,can_view,can_approve) VALUES (2,8,3,5,1,1)");
        }
        session = factory.openSession();
        mapper = session.getMapper(NotificationMapper.class);
    }

    @AfterEach
    void close() {
        if (session != null) session.close();
    }

    @Test
    void duplicateEventPreservesReadTimestampAndContents() {
        var item = insert(5, 7, "PUBLISH:1", "DOCUMENT_PUBLISHED");
        assertThat(mapper.markVisibleRead(item.getId(), access(5), false)).isEqualTo(1);
        var before = mapper.selectVisible(item.getId(), access(5), false);
        insert(5, 7, "PUBLISH:1", "DOCUMENT_PUBLISHED");
        var page = mapper.selectVisiblePage(new Page<>(1, 10), access(5), false, false);
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getRecords().getFirst().getReadAt()).isEqualTo(before.getReadAt());
        assertThat(mapper.countVisibleUnread(access(5), false)).isZero();
    }

    @Test
    void paginationAndReadAllRemainIsolatedByRecipientAndVisibility() {
        var own = insert(5, 7, "PUBLISH:1", "DOCUMENT_PUBLISHED");
        var privateDoc = insert(5, 8, "PUBLISH:2", "DOCUMENT_PUBLISHED");
        var other = insert(6, 7, "PUBLISH:1", "DOCUMENT_PUBLISHED");
        var filter = access(5);
        var page = mapper.selectVisiblePage(new Page<>(1, 1), filter, false, false);
        assertThat(page.getTotal()).isEqualTo(2);
        assertThat(page.getRecords()).hasSize(1);
        assertThat(mapper.selectVisible(other.getId(), filter, false)).isNull();
        assertThat(mapper.markVisibleRead(other.getId(), filter, false)).isZero();
        filter.setAllDepts(false);
        filter.setDeptIds(List.of(10L));
        assertThat(mapper.markVisibleRead(null, filter, false)).isEqualTo(1);
        assertThat(mapper.selectVisible(own.getId(), filter, false).getReadAt()).isNotNull();
        assertThat(mapper.selectVisible(privateDoc.getId(), access(5), false).getReadAt()).isNull();
        assertThat(mapper.selectVisible(other.getId(), access(6), false).getReadAt()).isNull();
    }

    @Test
    void revokedViewOrReviewPermissionHidesOldNotifications() throws Exception {
        var item = insert(5, 8, "SUBMIT:1", "APPROVAL_SUBMITTED");
        assertThat(mapper.countVisibleUnread(access(5), true)).isEqualTo(1);
        assertThat(mapper.selectVisible(item.getId(), access(5), false)).isNull();
        session.getConnection().createStatement().executeUpdate("UPDATE doc_permission_rule SET can_approve=0");
        session.clearCache();
        assertThat(mapper.countVisibleUnread(access(5), true)).isZero();
        session.getConnection().createStatement().executeUpdate("UPDATE doc_permission_rule SET can_approve=1,can_view=0");
        session.clearCache();
        assertThat(mapper.selectVisiblePage(new Page<>(1, 10), access(5), true, false).getTotal()).isZero();
        var emptyScope = access(5);
        emptyScope.setAllDepts(false);
        assertThat(mapper.countVisibleUnread(emptyScope, true)).isZero();
    }

    @Test
    void unreadOnlyAndRollbackUseTheSameDatabaseTransaction() {
        var item = insert(5, 7, "PUBLISH:1", "DOCUMENT_PUBLISHED");
        mapper.markVisibleRead(item.getId(), access(5), false);
        insert(5, 7, "PUBLISH:2", "DOCUMENT_PUBLISHED");
        assertThat(mapper.selectVisiblePage(new Page<>(1, 10), access(5), false, true).getTotal()).isEqualTo(1);
        session.rollback();
        assertThat(mapper.countVisibleUnread(access(5), false)).isZero();
        assertThat(mapper.selectVisiblePage(new Page<>(1, 10), access(5), false, false).getTotal()).isZero();
    }

    @Test
    void currentRoleDepartmentAndSelfScopesApplyToInboxQueries() throws Exception {
        insert(5, 8, "SUBMIT:1", "APPROVAL_SUBMITTED");
        try (var sql = session.getConnection().createStatement()) {
            sql.executeUpdate("DELETE FROM doc_permission_rule");
            sql.executeUpdate("UPDATE doc_document SET access_policy=2 WHERE id=8");
            sql.executeUpdate("INSERT INTO doc_permission_rule (target_type,target_id,subject_type,subject_id,can_view,can_approve) VALUES (1,2,1,30,1,1)");
        }
        session.clearCache();
        var filter = access(5);
        filter.setRoleIds(List.of(30L));
        assertThat(mapper.countVisibleUnread(filter, true)).isEqualTo(1);
        filter.setRoleIds(List.of());
        assertThat(mapper.countVisibleUnread(filter, true)).isZero();
        filter.setAllDepts(false);
        filter.setSelfOnly(true);
        filter.setRoleIds(List.of(30L));
        assertThat(mapper.countVisibleUnread(filter, true)).isZero();
        filter.setAdmin(true);
        assertThat(mapper.countVisibleUnread(filter, true)).isEqualTo(1);
    }

    @Test
    void accountRemindersAreAdminOnlyIndependentOfDocumentsAndReadIsIsolated() throws Exception {
        var own = accountReminder(5);
        var other = accountReminder(6);
        var admin = access(5);
        admin.setAdmin(true);
        assertThat(mapper.countVisibleUnread(admin, false)).isEqualTo(1);
        assertThat(mapper.selectVisiblePage(new Page<>(1, 10), admin, false, false).getTotal()).isEqualTo(1);
        assertThat(mapper.selectVisible(own.getId(), access(5), false)).isNull();
        var nonAdmin = access(6);
        nonAdmin.setAdmin(true); // A stale session admin flag alone must not grant account access.
        assertThat(mapper.selectVisible(other.getId(), nonAdmin, false)).isNull();
        assertThat(mapper.markVisibleRead(other.getId(), admin, false)).isZero();
        assertThat(mapper.markVisibleRead(null, admin, false)).isEqualTo(1);
        var readAt = mapper.selectVisible(own.getId(), admin, false).getReadAt();
        accountReminder(5);
        assertThat(mapper.selectVisible(own.getId(), admin, false).getReadAt()).isEqualTo(readAt);
        assertThat(mapper.selectAccountCheckRecipientIds("ACCOUNT_CHECK:2026-12-20:1", List.of(5L, 6L))).containsExactlyInAnyOrder(5L, 6L);
        session.getConnection().createStatement().executeUpdate("UPDATE sys_user SET is_admin=0 WHERE id=5");
        session.clearCache();
        assertThat(mapper.countVisibleUnread(admin, false)).isZero();
        assertThat(mapper.selectVisible(own.getId(), admin, false)).isNull();
        assertThat(mapper.markVisibleRead(null, admin, false)).isZero();
    }

    @Test
    void disabledAdminCannotReadAccountRemindersAndRollbackRemovesAllParts() throws Exception {
        var row = accountReminder(5);
        var admin = access(5);
        admin.setAdmin(true);
        session.getConnection().createStatement().executeUpdate("UPDATE sys_user SET status=0 WHERE id=5");
        session.clearCache();
        assertThat(mapper.selectVisible(row.getId(), admin, false)).isNull();
        assertThat(mapper.selectVisiblePage(new Page<>(1, 10), admin, false, false).getTotal()).isZero();
        assertThat(mapper.markVisibleRead(row.getId(), admin, false)).isZero();
        session.rollback();
        assertThat(mapper.selectAccountCheckRecipientIds("ACCOUNT_CHECK:2026-12-20:1", List.of(5L, 6L))).isEmpty();
    }

    @Test
    void accountQueryProjectsOnlyNeededColumnsAndExcludesDisabledRolesAndUsers() throws Exception {
        try (var sql = session.getConnection().createStatement()) {
            sql.executeUpdate("INSERT INTO sys_dept (id,dept_name,dept_code,status) VALUES (10,'部门','D10',0)");
            sql.executeUpdate("UPDATE sys_user SET dept_id=10 WHERE id=5");
            sql.executeUpdate("INSERT INTO sys_role (id,role_code,role_name,data_scope,status) VALUES (1,'R1','启用角色',4,1),(2,'R2','停用角色',1,0)");
            sql.executeUpdate("INSERT INTO sys_user_role (user_id,role_id) VALUES (5,1),(5,2)");
        }
        var accounts = session.getMapper(com.twd.doccenter.module.system.mapper.AccountCheckMapper.class);
        assertThat(accounts.selectEnabledAdminIds()).containsExactly(5L);
        assertThat(accounts.selectAccountsAfter(0, 1)).singleElement().satisfies(user -> {
            assertThat(user.getId()).isEqualTo(5L);
            assertThat(user.getExistingDeptId()).isEqualTo(10L);
            assertThat(user.getDeptStatus()).isZero();
        });
        assertThat(accounts.selectAccountsAfter(5, 200)).extracting(user -> user.getId()).containsExactly(6L);
        assertThat(accounts.selectEnabledRoles(List.of(5L))).singleElement().satisfies(role -> {
            assertThat(role.getRoleId()).isEqualTo(1L);
            assertThat(role.getDataScope()).isEqualTo(4);
        });
        session.getConnection().createStatement().executeUpdate("UPDATE sys_user SET status=0 WHERE id=6");
        session.clearCache();
        assertThat(accounts.selectAccountsAfter(5, 200)).isEmpty();
    }

    @Test
    void actualServiceTransactionRollsBackAllRecipientsThenDeduplicatesCommittedRun() throws Exception {
        try (var connection = DriverManager.getConnection(URL, "root", ""); var sql = connection.createStatement()) {
            sql.executeUpdate("UPDATE sys_user SET is_admin=1 WHERE id=6");
        }
        var template = new org.mybatis.spring.SqlSessionTemplate(factory);
        var realNotifications = template.getMapper(NotificationMapper.class);
        var accounts = template.getMapper(com.twd.doccenter.module.system.mapper.AccountCheckMapper.class);
        var failing = org.mockito.Mockito.mock(NotificationMapper.class, org.mockito.AdditionalAnswers.delegatesTo(realNotifications));
        var attempts = new java.util.concurrent.atomic.AtomicInteger();
        org.mockito.Mockito.doAnswer(call -> {
            if (attempts.incrementAndGet() == 2) throw new IllegalStateException("second recipient failed");
            return realNotifications.insertOnce(call.getArgument(0));
        }).when(failing).insertOnce(org.mockito.ArgumentMatchers.any());
        var manager = new org.springframework.jdbc.datasource.DataSourceTransactionManager(factory.getConfiguration().getEnvironment().getDataSource());
        var target = new com.twd.doccenter.module.notification.service.AccountCheckService(accounts, failing);
        var proxyFactory = new org.springframework.aop.framework.ProxyFactory(target);
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice(new org.springframework.transaction.interceptor.TransactionInterceptor(manager,
                new org.springframework.transaction.annotation.AnnotationTransactionAttributeSource()));
        var service = (com.twd.doccenter.module.notification.service.AccountCheckService) proxyFactory.getProxy();
        org.assertj.core.api.Assertions.assertThatThrownBy(service::scan).isInstanceOf(IllegalStateException.class);
        assertThat(realNotifications.selectCount(null)).isZero();

        // Two simultaneous application starts must commit a single daily snapshot per recipient.
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var start = new java.util.concurrent.CountDownLatch(1);
            var runs = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 2; i++) runs.add(pool.submit(() -> {
                try {
                    start.await();
                    service.scan();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(interrupted);
                }
            }));
            start.countDown();
            for (var run : runs) run.get(15, java.util.concurrent.TimeUnit.SECONDS);
        }
        var rows = realNotifications.selectList(null);
        assertThat(rows).hasSize(2);
        assertThat(rows).allSatisfy(row -> {
            assertThat(row.getEventType()).isEqualTo("ACCOUNT_CHECK");
            assertThat(row.getDocumentId()).isNull();
        });
        service.scan();
        assertThat(realNotifications.selectList(null)).extracting(SysNotification::getId)
                .containsExactlyInAnyOrderElementsOf(rows.stream().map(SysNotification::getId).toList());
    }

    private SysNotification accountReminder(long user) {
        var row = new SysNotification();
        row.setRecipientUserId(user);
        row.setEventKey("ACCOUNT_CHECK:2026-12-20:1");
        row.setEventType("ACCOUNT_CHECK");
        row.setTitle("异常账号检查");
        row.setContent("账号 user：资料不完整");
        mapper.insertOnce(row);
        return row;
    }

    private SysNotification insert(long user, long document, String key, String type) {
        var row = new SysNotification();
        row.setRecipientUserId(user);
        row.setDocumentId(document);
        row.setVersionId(9L);
        row.setEventKey(key);
        row.setEventType(type);
        row.setTitle("测试通知");
        row.setContent("审批意见：通过");
        mapper.insertOnce(row);
        return row;
    }

    private DocumentAccessFilter access(long user) {
        var filter = new DocumentAccessFilter();
        filter.setUserId(user);
        filter.setAllDepts(true);
        filter.setDeptIds(List.of());
        filter.setRoleIds(List.of());
        return filter;
    }
}
