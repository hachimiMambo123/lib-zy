package com.twd.doccenter.module.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模块八（日志审计）的本地环境接口测试：跑真实 HTTP + MySQL + Redis，覆盖
 * 四类日志的分页与筛选、客户端（User-Agent）解析、文档类日志的可见性裁剪、
 * 操作日志不暴露底层请求细节、时间范围的边界校验、权限标识各自独立、以及"日志只能查不能写"。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9701 起的固定主键、文档编号统一带 {@code TWD-LOG-} 前缀；日志行由被测接口
 * 自身的行为产生（登录、新增文档、查看详情），跑完按测试数据范围清理。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class AuditApiTest {

    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    /** 系统超管：能看全部日志 */
    private static final long ADMIN_ID = 9701L;
    private static final String ADMIN = "twd_log_admin";
    /** 本部门（甲部门）数据范围的账号：有四个日志页的查看权限，但只看得见甲部门文档的日志 */
    private static final long SCOPED_ID = 9702L;
    private static final String SCOPED = "twd_log_scoped";
    /** 没有任何日志权限的账号；用例里再单独授一个"登录日志"看权限标识是否各自独立 */
    private static final long OUTSIDER_ID = 9703L;
    private static final String OUTSIDER = "twd_log_outsider";

    private static final long SCOPED_ROLE_ID = 9701L;
    private static final long OUTSIDER_ROLE_ID = 9702L;

    /** 初始化数据里的四个日志菜单（权限标识来源） */
    private static final long LOGIN_LOG_MENU_ID = 401L;
    private static final long OPER_LOG_MENU_ID = 402L;
    private static final long ACCESS_LOG_MENU_ID = 403L;
    private static final long CHANGE_LOG_MENU_ID = 404L;
    /** 文档台账菜单（权限标识 doc:document:view）：要看文档详情（进而产生访问日志）就得有它 */
    private static final long DOC_LEDGER_MENU_ID = 204L;

    private static final long ROOT_DEPT_ID = 9701L;
    private static final long DEPT_A_ID = 9702L;
    private static final long DEPT_B_ID = 9703L;
    private static final long CATEGORY_ID = 9701L;
    private static final String CATEGORY_CODE = "TWD_LOG_CAT";

    /** 甲部门的文档（本部门账号看得见） */
    private static final String DOC_A_NO = "TWD-LOG-001";
    /** 乙部门的文档（本部门账号看不见，它的日志也不该看得见） */
    private static final String DOC_B_NO = "TWD-LOG-002";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String adminToken;
    private String scopedToken;
    private long docAId;
    private long docBId;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();

        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, 0, '日志测试总公司', 'TWD_LOG_HQ', 1, 1)", ROOT_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, ?, '日志测试甲部门', 'TWD_LOG_A', 1, 1)", DEPT_A_ID, ROOT_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, ?, '日志测试乙部门', 'TWD_LOG_B', 2, 1)", DEPT_B_ID, ROOT_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '日志测试角色', 'TWD_LOG_ROLE', 2, 1)", SCOPED_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '日志无权限角色', 'TWD_LOG_NONE', 4, 1)", OUTSIDER_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '日志测试超管', ?, 1, 1)", ADMIN_ID, ADMIN, PASSWORD_HASH, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '日志测试本部门用户', ?, 1, 0)", SCOPED_ID, SCOPED, PASSWORD_HASH, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '日志测试无权限用户', ?, 1, 0)", OUTSIDER_ID, OUTSIDER, PASSWORD_HASH, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)",
                SCOPED_ID, SCOPED_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)",
                OUTSIDER_ID, OUTSIDER_ROLE_ID);
        for (long menuId : List.of(LOGIN_LOG_MENU_ID, OPER_LOG_MENU_ID, ACCESS_LOG_MENU_ID, CHANGE_LOG_MENU_ID,
                DOC_LEDGER_MENU_ID)) {
            jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                    SCOPED_ROLE_ID, menuId);
        }

        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, 0, '日志测试分类', ?, 1, 1)", CATEGORY_ID, CATEGORY_CODE);

        // 登录本身就会写登录日志：成功两条 + 故意失败一条
        adminToken = login(ADMIN, PASSWORD);
        scopedToken = login(SCOPED, PASSWORD);
        loginWithWrongPassword(SCOPED);

        // 通过接口新增文档：顺带产生操作日志（DOCUMENT_INSERT）与变更日志（CREATE_DOC）
        docAId = createDocumentViaApi(DOC_A_NO, "日志测试文档甲", DEPT_A_ID);
        docBId = createDocumentViaApi(DOC_B_NO, "日志测试文档乙", DEPT_B_ID);
        grantViewRule(docAId);
        grantViewRule(docBId);

        // 查看详情会产生访问日志（access_type = 1）：超管看两份，本部门账号看甲部门那份
        get("/api/doc/documents/" + docAId, adminToken, HttpStatus.OK);
        get("/api/doc/documents/" + docBId, adminToken, HttpStatus.OK);
        get("/api/doc/documents/" + docAId, scopedToken, HttpStatus.OK);

        // 一条失败的写操作日志（真实失败路径很少见，直接落一条用于验证"结果"筛选与错误信息展示）
        jdbcTemplate.update("INSERT INTO sys_oper_log (module_name, biz_type, biz_id, operator_user_id, "
                        + "operator_name, request_uri, request_method, operation_result, error_msg, ip) "
                        + "VALUES ('DOCUMENT', 'DOCUMENT_UPDATE', ?, ?, '日志测试超管', "
                        + "'/api/doc/documents', 'PUT', 0, '该文档已被他人修改，请刷新后重试', '127.0.0.1')",
                docAId, ADMIN_ID);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    /* ------------------------------ 登录日志 ------------------------------ */

    @Test
    @DisplayName("登录日志：成功与失败都留痕，账号/结果/IP/时间范围可筛，客户端列由 User-Agent 解析")
    void loginLogs() throws Exception {
        JsonNode page = get("/api/log/login-logs?pageNum=1&pageSize=50&username=" + SCOPED, adminToken,
                HttpStatus.OK).path("data");
        assertThat(page.path("total").asLong()).isEqualTo(2);

        JsonNode failed = get("/api/log/login-logs?pageNum=1&pageSize=50&username=" + SCOPED + "&loginResult=0",
                adminToken, HttpStatus.OK).path("data");
        assertThat(failed.path("total").asLong()).isEqualTo(1);
        JsonNode row = failed.path("records").get(0);
        assertThat(row.path("loginResult").asInt()).isZero();
        assertThat(row.path("userId").asLong()).isEqualTo(SCOPED_ID);
        assertThat(row.path("failReason").asText()).contains("密码错误");
        assertThat(row.path("userAgent").asText()).isNotBlank();
        assertThat(row.path("createdAt").asText()).isNotBlank();

        JsonNode byIp = get("/api/log/login-logs?pageNum=1&pageSize=50&username=" + SCOPED + "&ip=127.0.0.1",
                adminToken, HttpStatus.OK).path("data");
        assertThat(byIp.path("total").asLong()).isEqualTo(2);

        String today = LocalDate.now().toString();
        JsonNode byToday = get("/api/log/login-logs?pageNum=1&pageSize=50&username=" + SCOPED
                + "&beginDate=" + today + "&endDate=" + today, adminToken, HttpStatus.OK).path("data");
        assertThat(byToday.path("total").asLong()).isEqualTo(2);

        String yesterday = LocalDate.now().minusDays(1).toString();
        JsonNode byYesterday = get("/api/log/login-logs?pageNum=1&pageSize=50&username=" + SCOPED
                + "&beginDate=" + yesterday + "&endDate=" + yesterday, adminToken, HttpStatus.OK).path("data");
        assertThat(byYesterday.path("total").asLong()).isZero();
    }

    @Test
    @DisplayName("登录日志：结束日期早于开始日期被拒绝")
    void loginLogRangeValidated() throws Exception {
        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();
        JsonNode response = get("/api/log/login-logs?pageNum=1&pageSize=10&beginDate=" + today
                + "&endDate=" + yesterday, adminToken, HttpStatus.BAD_REQUEST);
        assertThat(response.path("message").asText()).contains("结束日期不能早于开始日期");
    }

    /* ------------------------------ 操作日志 ------------------------------ */

    @Test
    @DisplayName("操作日志：按模块/业务类型/业务ID/结果筛选，且不返回底层请求细节")
    void operLogs() throws Exception {
        JsonNode page = get("/api/log/oper-logs?pageNum=1&pageSize=50&moduleName=DOCUMENT"
                + "&bizType=DOCUMENT_INSERT&bizId=" + docAId, adminToken, HttpStatus.OK).path("data");
        assertThat(page.path("total").asLong()).isEqualTo(1);
        JsonNode row = page.path("records").get(0);
        assertThat(row.path("moduleName").asText()).isEqualTo("DOCUMENT");
        assertThat(row.path("bizType").asText()).isEqualTo("DOCUMENT_INSERT");
        assertThat(row.path("bizId").asLong()).isEqualTo(docAId);
        assertThat(row.path("operatorUserId").asLong()).isEqualTo(ADMIN_ID);
        assertThat(row.path("operatorName").asText()).isEqualTo("日志测试超管");
        assertThat(row.path("operationResult").asInt()).isEqualTo(1);
        // 不向前端暴露底层请求细节：这两列在库里照常写入，但接口不下发
        assertThat(row.has("requestUri")).isFalse();
        assertThat(row.has("requestMethod")).isFalse();
        assertThat(jdbcTemplate.queryForObject("SELECT request_uri FROM sys_oper_log "
                + "WHERE biz_id = ? AND biz_type = 'DOCUMENT_INSERT'", String.class, docAId))
                .isEqualTo("/api/doc/documents");

        // 按操作人姓名筛：两条新增都在
        JsonNode byOperator = get("/api/log/oper-logs?pageNum=1&pageSize=50&operatorName=日志测试超管"
                + "&bizType=DOCUMENT_INSERT", adminToken, HttpStatus.OK).path("data");
        assertThat(byOperator.path("total").asLong()).isEqualTo(2);

        // 按结果筛：成功与失败各自查得出来（本地库里还有别的用例留下的记录，因此都带上本次测试的收敛条件）
        JsonNode success = get("/api/log/oper-logs?pageNum=1&pageSize=50&bizType=DOCUMENT_INSERT"
                + "&operatorName=日志测试超管&operationResult=1", adminToken, HttpStatus.OK).path("data");
        assertThat(success.path("total").asLong()).isEqualTo(2);
        JsonNode failure = get("/api/log/oper-logs?pageNum=1&pageSize=50&bizType=DOCUMENT_UPDATE"
                + "&operationResult=0&bizId=" + docAId, adminToken, HttpStatus.OK).path("data");
        assertThat(failure.path("total").asLong()).isEqualTo(1);
        assertThat(failure.path("records").get(0).path("errorMsg").asText()).contains("已被他人修改");
    }

    /* ------------------------------ 文档访问日志 ------------------------------ */

    @Test
    @DisplayName("文档访问日志：查看详情留痕，超管看得见两处、按编号/操作人/类型可筛")
    void accessLogsForAdmin() throws Exception {
        JsonNode page = get("/api/log/doc-access-logs?pageNum=1&pageSize=50&docNo=TWD-LOG-", adminToken,
                HttpStatus.OK).path("data");
        assertThat(page.path("total").asLong()).isEqualTo(3);
        JsonNode row = page.path("records").get(0);
        assertThat(row.path("accessType").asInt()).isEqualTo(1);
        assertThat(row.path("docNo").asText()).startsWith("TWD-LOG-");
        assertThat(row.path("docName").asText()).contains("日志测试文档");
        assertThat(row.path("resultStatus").asInt()).isEqualTo(1);
        assertThat(row.path("versionId").isNull()).isTrue();
        assertThat(row.path("createdAt").asText()).isNotBlank();

        JsonNode byOperator = get("/api/log/doc-access-logs?pageNum=1&pageSize=50&docNo=TWD-LOG-"
                + "&operatorName=日志测试本部门用户", adminToken, HttpStatus.OK).path("data");
        assertThat(byOperator.path("total").asLong()).isEqualTo(1);
        assertThat(byOperator.path("records").get(0).path("operatorName").asText()).isEqualTo("日志测试本部门用户");

        JsonNode byType = get("/api/log/doc-access-logs?pageNum=1&pageSize=50&docNo=TWD-LOG-&accessType=3",
                adminToken, HttpStatus.OK).path("data");
        assertThat(byType.path("total").asLong()).isZero();

        // 关键字同时匹配编号与名称
        JsonNode byKeyword = get("/api/log/doc-access-logs?pageNum=1&pageSize=50&keyword=日志测试文档甲",
                adminToken, HttpStatus.OK).path("data");
        assertThat(byKeyword.path("total").asLong()).isEqualTo(2);
        assertThat(byKeyword.path("records").get(0).path("docNo").asText()).isEqualTo(DOC_A_NO);
    }

    /* ------------------------------ 文档变更日志 ------------------------------ */

    @Test
    @DisplayName("文档变更日志：新建文档留有前后快照，按编号/变更类型/操作人可筛")
    void changeLogs() throws Exception {
        JsonNode page = get("/api/log/doc-change-logs?pageNum=1&pageSize=50&docNo=" + DOC_A_NO
                + "&changeType=CREATE_DOC", adminToken, HttpStatus.OK).path("data");
        assertThat(page.path("total").asLong()).isEqualTo(1);
        JsonNode row = page.path("records").get(0);
        assertThat(row.path("changeType").asText()).isEqualTo("CREATE_DOC");
        assertThat(row.path("docNo").asText()).isEqualTo(DOC_A_NO);
        assertThat(row.path("docName").asText()).isEqualTo("日志测试文档甲");
        assertThat(row.path("changeSummary").asText()).contains("新建文档");
        assertThat(row.path("beforeJson").isNull()).isTrue();
        assertThat(row.path("afterJson").asText()).contains(DOC_A_NO);
        assertThat(row.path("operatorName").asText()).isEqualTo("日志测试超管");

        // 版本号筛选：新建文档没有版本，按版本号查不到
        JsonNode byVersion = get("/api/log/doc-change-logs?pageNum=1&pageSize=50&docNo=" + DOC_A_NO
                + "&versionNo=1.0", adminToken, HttpStatus.OK).path("data");
        assertThat(byVersion.path("total").asLong()).isZero();

        JsonNode byOperator = get("/api/log/doc-change-logs?pageNum=1&pageSize=50&docNo=TWD-LOG-"
                + "&operatorName=日志测试超管&changeType=CREATE_DOC", adminToken, HttpStatus.OK).path("data");
        assertThat(byOperator.path("total").asLong()).isEqualTo(2);
    }

    /* ------------------------------ 可见性裁剪 ------------------------------ */

    @Test
    @DisplayName("文档类日志按文档可见性裁剪：本部门账号看不见别的部门文档的访问/变更日志")
    void documentLogsRespectDocumentVisibility() throws Exception {
        // 超管：两份文档的日志都看得见
        assertThat(get("/api/log/doc-access-logs?pageNum=1&pageSize=50&docNo=TWD-LOG-", adminToken,
                HttpStatus.OK).path("data").path("total").asLong()).isEqualTo(3);
        assertThat(get("/api/log/doc-change-logs?pageNum=1&pageSize=50&docNo=TWD-LOG-&changeType=CREATE_DOC",
                adminToken, HttpStatus.OK).path("data").path("total").asLong()).isEqualTo(2);

        // 本部门账号（甲部门）：只看得见甲部门那份文档的日志
        JsonNode access = get("/api/log/doc-access-logs?pageNum=1&pageSize=50&docNo=TWD-LOG-", scopedToken,
                HttpStatus.OK).path("data");
        assertThat(access.path("total").asLong()).isEqualTo(2);
        access.path("records").forEach(record ->
                assertThat(record.path("docNo").asText()).isEqualTo(DOC_A_NO));

        JsonNode change = get("/api/log/doc-change-logs?pageNum=1&pageSize=50&docNo=TWD-LOG-", scopedToken,
                HttpStatus.OK).path("data");
        assertThat(change.path("total").asLong()).isEqualTo(1);
        assertThat(change.path("records").get(0).path("docNo").asText()).isEqualTo(DOC_A_NO);

        // 登录日志与操作日志是平台级审计，不按部门裁剪：本部门账号也看得到超管的操作，
        // 包括他"看不见的那份文档"（乙部门）上面的操作记录
        JsonNode oper = get("/api/log/oper-logs?pageNum=1&pageSize=50&bizType=DOCUMENT_INSERT"
                + "&operatorName=日志测试超管", scopedToken, HttpStatus.OK).path("data");
        assertThat(oper.path("total").asLong()).isEqualTo(2);
    }

    /* ------------------------------ 权限与只读 ------------------------------ */

    @Test
    @DisplayName("权限：没有日志权限标识的账号四个接口都被拦下，权限标识各自独立")
    void permissionRequired() throws Exception {
        String outsiderToken = login(OUTSIDER, PASSWORD);
        for (String path : List.of("/api/log/login-logs", "/api/log/oper-logs",
                "/api/log/doc-access-logs", "/api/log/doc-change-logs")) {
            JsonNode forbidden = get(path + "?pageNum=1&pageSize=10", outsiderToken, HttpStatus.FORBIDDEN);
            assertThat(forbidden.path("message").asText()).contains("没有该操作的权限");
        }

        // 只授「登录日志」一个标识：能看登录日志，另外三个仍然 403
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                OUTSIDER_ROLE_ID, LOGIN_LOG_MENU_ID);
        String partialToken = login(OUTSIDER, PASSWORD);
        get("/api/log/login-logs?pageNum=1&pageSize=10", partialToken, HttpStatus.OK);
        get("/api/log/oper-logs?pageNum=1&pageSize=10", partialToken, HttpStatus.FORBIDDEN);
        get("/api/log/doc-access-logs?pageNum=1&pageSize=10", partialToken, HttpStatus.FORBIDDEN);
        get("/api/log/doc-change-logs?pageNum=1&pageSize=10", partialToken, HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("日志只读：四个路径都没有写入入口（POST 被拒）")
    void logsAreReadOnly() {
        for (String path : List.of("/api/log/login-logs", "/api/log/oper-logs",
                "/api/log/doc-access-logs", "/api/log/doc-change-logs")) {
            JsonNode response = exchange(HttpMethod.POST, path, Map.of(), adminToken, HttpStatus.BAD_REQUEST);
            assertThat(response.path("message").asText()).contains("请求方法不被支持");
        }
    }

    /* ------------------------------ 测试工具 ------------------------------ */

    /** 通过接口新增文档，返回新文档ID（顺带产生一条成功操作日志与一条 CREATE_DOC 变更日志） */
    private long createDocumentViaApi(String docNo, String docName, long deptId) {
        JsonNode response = post("/api/doc/documents", Map.of(
                "docNo", docNo,
                "docName", docName,
                "categoryId", CATEGORY_ID,
                "deptId", deptId,
                "ownerUserId", ADMIN_ID,
                "accessPolicy", 2), adminToken, HttpStatus.OK);
        return response.path("data").asLong();
    }

    /** 给文档配一条"本部门账号所在角色可查看"的文档级规则 */
    private void grantViewRule(long documentId) {
        jdbcTemplate.update("INSERT INTO doc_permission_rule (target_type, target_id, subject_type, subject_id, "
                + "can_view, created_by) VALUES (2, ?, 1, ?, 1, ?)",
                documentId, SCOPED_ROLE_ID, ADMIN_ID);
    }

    private String login(String username, String password) throws Exception {
        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/login",
                Map.of("username", username, "password", password), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return readTree(response.getBody()).path("data").path("token").asText();
    }

    private void loginWithWrongPassword(String username) {
        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/login",
                Map.of("username", username, "password", "wrong-password"), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private JsonNode get(String url, String token, HttpStatus expected) {
        return exchange(HttpMethod.GET, url, null, token, expected);
    }

    private JsonNode post(String url, Object body, String token, HttpStatus expected) {
        return exchange(HttpMethod.POST, url, body, token, expected);
    }

    private JsonNode exchange(HttpMethod method, String url, Object body, String token, HttpStatus expected) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        String payload = body == null ? null : writeJson(body);
        ResponseEntity<String> response = restTemplate.exchange(url, method, new HttpEntity<>(payload, headers),
                String.class);
        assertThat(response.getStatusCode())
                .as("url=%s body=%s response=%s", url, payload, response.getBody())
                .isEqualTo(expected);
        return readTree(response.getBody());
    }

    private void cleanUp() {
        // 日志按测试文档范围清理（先清日志，再删文档）
        String testDocIds = "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-LOG-%')";
        jdbcTemplate.update("DELETE FROM sys_login_log WHERE username LIKE 'twd_log_%'");
        jdbcTemplate.update("DELETE FROM sys_oper_log WHERE biz_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_access_log WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_change_log WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_permission_rule WHERE target_type = 2 AND target_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_document WHERE doc_no LIKE 'TWD-LOG-%'");
        jdbcTemplate.update("DELETE FROM doc_category WHERE category_code = ?", CATEGORY_CODE);
        jdbcTemplate.update("DELETE FROM sys_role_menu WHERE role_id IN (?, ?)", SCOPED_ROLE_ID, OUTSIDER_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (?, ?)", SCOPED_ID, OUTSIDER_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?, ?)", ADMIN_ID, SCOPED_ID, OUTSIDER_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id IN (?, ?)", SCOPED_ROLE_ID, OUTSIDER_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id IN (?, ?, ?)", DEPT_A_ID, DEPT_B_ID, ROOT_DEPT_ID);
    }

    private String writeJson(Object body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception ex) {
            throw new IllegalStateException("请求体序列化失败", ex);
        }
    }

    private JsonNode readTree(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            throw new IllegalStateException("响应体不是合法 JSON：" + body, ex);
        }
    }
}
