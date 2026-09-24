package com.twd.doccenter.module.dashboard;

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
 * 模块二（首页工作台）的本地环境接口测试：跑真实 HTTP + MySQL + Redis，覆盖
 * 四个指标的取数与口径、三个图表的结构与增量、环比算法、文档可见性裁剪、以及"只要求登录"。
 *
 * <p>断言策略：本地库里还有别的模块的自测数据，因此**不写死绝对值**，而是
 * ① 结构类断言（分类齐全、顺序固定、合计与卡片一致）；
 * ② 增量断言（造一份数据后看数字涨了多少）；
 * ③ 与测试里独立算出的 SQL 值比对（环比这类）。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9901 起的固定主键、文档编号统一带 {@code TWD-DASH-} 前缀。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class DashboardApiTest {

    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    private static final long ADMIN_ID = 9901L;
    private static final String ADMIN = "twd_dash_admin";
    /** 数据范围限制在甲部门的账号：用来验证"指标随角色数据范围展示" */
    private static final long SCOPED_ID = 9902L;
    private static final String SCOPED = "twd_dash_scoped";

    private static final long SCOPED_ROLE_ID = 9901L;
    private static final long DEPT_A_ID = 9901L;
    private static final long DEPT_B_ID = 9902L;
    private static final long CATEGORY_ID = 9901L;
    private static final String CATEGORY_CODE = "TWD_DASH_CAT";

    private static final String DOC_A_NO = "TWD-DASH-001";
    private static final String DOC_B_NO = "TWD-DASH-002";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String adminToken;
    private String scopedToken;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();

        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, 0, '首页测试甲部门', 'TWD_DASH_A', 1, 1)", DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, 0, '首页测试乙部门', 'TWD_DASH_B', 2, 1)", DEPT_B_ID);
        // 数据范围：自定义部门（只含甲部门）
        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '首页测试角色', 'TWD_DASH_ROLE', 5, 1)", SCOPED_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_role_dept_scope (role_id, dept_id) VALUES (?, ?)",
                SCOPED_ROLE_ID, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '首页测试超管', ?, 1, 1)", ADMIN_ID, ADMIN, PASSWORD_HASH, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '首页测试部门用户', ?, 1, 0)", SCOPED_ID, SCOPED, PASSWORD_HASH, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)",
                SCOPED_ID, SCOPED_ROLE_ID);
        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, 0, '首页测试分类', ?, 1, 1)", CATEGORY_ID, CATEGORY_CODE);
        // 分类上给"首页测试角色"配可查看：甲部门的文档对部门账号可见
        jdbcTemplate.update("INSERT INTO doc_permission_rule (target_type, target_id, subject_type, subject_id, "
                + "can_view, created_by) VALUES (1, ?, 1, ?, 1, ?)",
                CATEGORY_ID, SCOPED_ROLE_ID, ADMIN_ID);

        adminToken = login(ADMIN, PASSWORD);
        scopedToken = login(SCOPED, PASSWORD);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    /* ------------------------------ 结构与口径 ------------------------------ */

    @Test
    @DisplayName("结构：四个指标卡片 + 三个图表齐全，分类固定（8 类文件、6 类操作、7 天趋势）")
    void dashboardStructure() throws Exception {
        JsonNode data = getDashboard(adminToken);
        for (String metric : List.of("operationFlow", "documentTotal", "dailyUpload", "dailyApproval")) {
            JsonNode node = data.path(metric);
            assertThat(node.has("value")).as(metric).isTrue();
            assertThat(node.has("subtitle")).as(metric).isTrue();
            assertThat(node.has("changePercent")).as(metric).isTrue();
        }
        // 各类型文件数量：八类固定顺序（前六类与线上一致，后两类补齐所有后缀）
        assertThat(labels(data.path("fileTypeCounts"))).containsExactly(
                "PDF文档", "Word文档", "Excel表格", "PPT演示", "CAD图纸", "图片文件", "视频文件", "其他文件");
        // 操作类型分布：六类固定顺序（与线上图例一致）
        assertThat(labels(data.path("operationTypes"))).containsExactly(
                "新增文档", "编辑修改", "删除操作", "审批处理", "下载导出", "其他操作");
        // 近 7 日趋势：7 个点，最后一个点是今天（M/D）
        JsonNode trend = data.path("trend");
        assertThat(trend.size()).isEqualTo(7);
        LocalDate today = LocalDate.now();
        assertThat(trend.get(6).path("date").asText())
                .isEqualTo(today.getMonthValue() + "/" + today.getDayOfMonth());
        assertThat(trend.get(0).path("date").asText())
                .isEqualTo(today.minusDays(6).getMonthValue() + "/" + today.minusDays(6).getDayOfMonth());

        // 操作类型分布的合计与「今日操作流水」一致（同一个取数口径）
        long operationSum = sum(data.path("operationTypes"));
        assertThat(operationSum).isEqualTo(data.path("operationFlow").path("value").asLong());
    }

    @Test
    @DisplayName("口径：四个指标与测试里独立算的 SQL 值一致，趋势与文件类型按日/按后缀对得上")
    void dashboardMatchesIndependentQueries() throws Exception {
        JsonNode data = getDashboard(adminToken);

        long operToday = count("SELECT COUNT(*) FROM sys_oper_log WHERE created_at >= CURDATE()");
        long operSuccess = count("SELECT COUNT(*) FROM sys_oper_log WHERE created_at >= CURDATE() "
                + "AND operation_result = 1");
        long operFailure = count("SELECT COUNT(*) FROM sys_oper_log WHERE created_at >= CURDATE() "
                + "AND operation_result = 0");
        assertThat(data.path("operationFlow").path("value").asLong()).isEqualTo(operToday);
        assertThat(data.path("operationFlow").path("subtitle").asText())
                .isEqualTo("成功 " + operSuccess + " / 失败 " + operFailure);

        long documents = count("SELECT COUNT(*) FROM doc_document");
        long addedThisYear = count("SELECT COUNT(*) FROM doc_document WHERE created_at >= MAKEDATE(YEAR(CURDATE()), 1)");
        assertThat(data.path("documentTotal").path("value").asLong()).isEqualTo(documents);
        assertThat(data.path("documentTotal").path("subtitle").asText()).isEqualTo("本年新增 " + addedThisYear);

        long versionsToday = count("SELECT COUNT(*) FROM doc_version WHERE created_at >= CURDATE()");
        assertThat(data.path("dailyUpload").path("value").asLong()).isEqualTo(versionsToday);
        assertThat(data.path("dailyUpload").path("subtitle").asText()).isEqualTo("今日新增上传文档数量");

        long approvalsToday = count("SELECT COUNT(*) FROM wf_approval_log "
                + "WHERE action_type IN ('APPROVE','REJECT') AND created_at >= CURDATE()");
        assertThat(data.path("dailyApproval").path("value").asLong()).isEqualTo(approvalsToday);
        assertThat(data.path("dailyApproval").path("subtitle").asText()).isEqualTo("今日审批处理总次数");

        // 文件类型分布：合计等于"版本上引用的原文件数"，PDF 桶等于其中的 pdf
        long files = count("SELECT COUNT(*) FROM doc_version v JOIN doc_file_object f ON f.id = v.file_id");
        assertThat(sum(data.path("fileTypeCounts"))).isEqualTo(files);
        long pdfFiles = count("SELECT COUNT(*) FROM doc_version v JOIN doc_file_object f ON f.id = v.file_id "
                + "WHERE f.file_ext = 'pdf'");
        assertThat(field(data.path("fileTypeCounts"), "PDF文档")).isEqualTo(pdfFiles);

        // 近 7 日趋势：上传数合计等于 7 天内新增的版本数，访问量合计等于 7 天内的访问日志条数
        long uploadsInWeek = count("SELECT COUNT(*) FROM doc_version WHERE created_at >= CURDATE() - INTERVAL 6 DAY");
        long accessesInWeek = count("SELECT COUNT(*) FROM doc_access_log WHERE created_at >= CURDATE() - INTERVAL 6 DAY");
        assertThat(sumField(data.path("trend"), "uploadCount")).isEqualTo(uploadsInWeek);
        assertThat(sumField(data.path("trend"), "accessCount")).isEqualTo(accessesInWeek);
    }

    @Test
    @DisplayName("环比：按「与上一期比」的百分比算，上一期为 0 而本期有值记 +100%")
    void changePercent() throws Exception {
        // 造两条昨天的操作日志，让"上期"有确定的值
        jdbcTemplate.update("INSERT INTO sys_oper_log (module_name, biz_type, biz_id, operator_user_id, "
                        + "operator_name, request_uri, request_method, operation_result, ip, created_at) "
                        + "VALUES ('DOCUMENT', 'DOCUMENT_UPDATE', ?, ?, '首页测试超管', '/api/doc/documents', "
                        + "'PUT', 1, '127.0.0.1', CURDATE() - INTERVAL 1 DAY)",
                -1L, ADMIN_ID);
        jdbcTemplate.update("INSERT INTO sys_oper_log (module_name, biz_type, biz_id, operator_user_id, "
                        + "operator_name, request_uri, request_method, operation_result, ip, created_at) "
                        + "VALUES ('DOCUMENT', 'DOCUMENT_UPDATE', ?, ?, '首页测试超管', '/api/doc/documents', "
                        + "'PUT', 1, '127.0.0.1', CURDATE() - INTERVAL 1 DAY)",
                -2L, ADMIN_ID);

        JsonNode data = getDashboard(adminToken);
        long today = data.path("operationFlow").path("value").asLong();
        long yesterday = count("SELECT COUNT(*) FROM sys_oper_log "
                + "WHERE created_at >= CURDATE() - INTERVAL 1 DAY AND created_at < CURDATE()");
        // 今天这几轮测试至少写了登录日志，因此上期只可能是"有值"的情况：按 (本期-上期)/上期 算
        assertThat(yesterday).isGreaterThan(0);
        int expected = (int) Math.round((today - yesterday) * 100.0 / yesterday);
        assertThat(data.path("operationFlow").path("changePercent").asInt()).isEqualTo(expected);

        // 当日上传文档：同样与独立算出的值比对（本地库里今天本来就有别的版本）
        long uploadToday = count("SELECT COUNT(*) FROM doc_version WHERE created_at >= CURDATE()");
        long uploadYesterday = count("SELECT COUNT(*) FROM doc_version WHERE created_at >= CURDATE() - INTERVAL 1 DAY "
                + "AND created_at < CURDATE()");
        assertThat(data.path("dailyUpload").path("value").asLong()).isEqualTo(uploadToday);
        assertThat(data.path("dailyUpload").path("changePercent").asInt())
                .isEqualTo(expectedChangePercent(uploadToday, uploadYesterday));
    }

    /* ------------------------------ 增量与可见性 ------------------------------ */

    @Test
    @DisplayName("增量：新增文档 + 上传版本 + 访问 + 操作，四个指标与三个图表同步变化")
    void metricsFollowNewData() throws Exception {
        JsonNode before = getDashboard(adminToken);
        long uploadsTodayBefore = before.path("dailyUpload").path("value").asLong();
        long documentsBefore = before.path("documentTotal").path("value").asLong();
        long pdfBefore = field(before.path("fileTypeCounts"), "PDF文档");
        long accessTodayBefore = before.path("trend").get(6).path("accessCount").asLong();
        long operBefore = before.path("operationFlow").path("value").asLong();

        // 建一份甲部门的文档 + 一条 pdf 版本 + 一条访问日志 + 一条操作日志
        long docId = createDocumentViaApi(DOC_A_NO, "首页测试文档甲", DEPT_A_ID);
        long fileId = insertPdfFileObject();
        jdbcTemplate.update("INSERT INTO doc_version (document_id, version_no, version_seq, version_type, status, "
                        + "file_id, file_upload_status, file_uploaded_at, is_current, approval_status, created_by) "
                        + "VALUES (?, '1.0', 1, 1, 3, ?, 2, NOW(), 1, 2, ?)", docId, fileId, ADMIN_ID);
        jdbcTemplate.update("INSERT INTO doc_access_log (document_id, access_type, operator_user_id, operator_name, "
                + "ip, result_status) VALUES (?, 1, ?, '首页测试超管', '127.0.0.1', 1)", docId, ADMIN_ID);
        jdbcTemplate.update("INSERT INTO sys_oper_log (module_name, biz_type, biz_id, operator_user_id, "
                        + "operator_name, request_uri, request_method, operation_result, ip) "
                        + "VALUES ('DOCUMENT', 'DOCUMENT_INSERT', ?, ?, '首页测试超管', '/api/doc/documents', "
                        + "'POST', 1, '127.0.0.1')", docId, ADMIN_ID);

        JsonNode after = getDashboard(adminToken);
        assertThat(after.path("documentTotal").path("value").asLong()).isEqualTo(documentsBefore + 1);
        assertThat(field(after.path("fileTypeCounts"), "PDF文档")).isEqualTo(pdfBefore + 1);
        assertThat(after.path("trend").get(6).path("accessCount").asLong()).isEqualTo(accessTodayBefore + 1);
        // 走接口新增文档本身写一条操作日志，手工插的那条是第二条 → 操作流水涨 2
        assertThat(after.path("operationFlow").path("value").asLong()).isEqualTo(operBefore + 2);
        assertThat(after.path("dailyUpload").path("value").asLong()).isEqualTo(uploadsTodayBefore + 1);
        // 操作类型分布：这两条都落在「新增文档」这一类，且合计仍与操作流水一致
        assertThat(field(after.path("operationTypes"), "新增文档"))
                .isEqualTo(field(before.path("operationTypes"), "新增文档") + 2);
        assertThat(sum(after.path("operationTypes"))).isEqualTo(after.path("operationFlow").path("value").asLong());
    }

    @Test
    @DisplayName("可见性：指标与图表随角色数据范围展示，看不见的部门的文档不计入")
    void metricsRespectDataScope() throws Exception {
        // 本地库里还有别的模块留下的数据，因此一律用「造数据前后的差值」断言
        JsonNode adminBefore = getDashboard(adminToken);
        JsonNode scopedBefore = getDashboard(scopedToken);
        long adminUploadsBefore = adminBefore.path("dailyUpload").path("value").asLong();
        long scopedUploadsBefore = scopedBefore.path("dailyUpload").path("value").asLong();

        // 甲部门的文档（部门账号看得见）＋ 乙部门的文档（部门账号的可见部门里没有它，看不见）
        createDocumentViaApi(DOC_A_NO, "首页测试文档甲", DEPT_A_ID);
        createDocumentViaApi(DOC_B_NO, "首页测试文档乙", DEPT_B_ID);
        long fileInB = insertPdfFileObject();
        jdbcTemplate.update("INSERT INTO doc_version (document_id, version_no, version_seq, version_type, status, "
                        + "file_id, file_upload_status, file_uploaded_at, is_current, approval_status, created_by) "
                        + "VALUES ((SELECT id FROM doc_document WHERE doc_no = ?), '1.0', 1, 1, 3, ?, 2, NOW(), 1, 2, ?)",
                DOC_B_NO, fileInB, ADMIN_ID);

        JsonNode admin = getDashboard(adminToken);
        JsonNode scoped = getDashboard(scopedToken);

        // 文档总数：超管多 2（两份都看得见），部门账号只多 1（乙部门那份不计入）
        assertThat(admin.path("documentTotal").path("value").asLong()
                - adminBefore.path("documentTotal").path("value").asLong()).isEqualTo(2);
        assertThat(scoped.path("documentTotal").path("value").asLong()
                - scopedBefore.path("documentTotal").path("value").asLong()).isEqualTo(1);

        // 各类型文件数量：带文件的那份在乙部门 → 超管多 1，部门账号一分不变
        assertThat(sum(admin.path("fileTypeCounts")) - sum(adminBefore.path("fileTypeCounts"))).isEqualTo(1);
        assertThat(sum(scoped.path("fileTypeCounts")) - sum(scopedBefore.path("fileTypeCounts"))).isZero();

        // 当日上传文档：乙部门新上传的版本只有超管算得进去
        assertThat(admin.path("dailyUpload").path("value").asLong()).isEqualTo(adminUploadsBefore + 1);
        assertThat(scoped.path("dailyUpload").path("value").asLong()).isEqualTo(scopedUploadsBefore);
    }

    @Test
    @DisplayName("只要求登录：不带令牌 401，普通账号（没有任何权限标识）也能看到首页")
    void dashboardOnlyRequiresLogin() throws Exception {
        get("/api/dashboard", null, HttpStatus.UNAUTHORIZED);
        // 部门账号没有授任何菜单权限，首页照样能开（与线上一致：首页是登录后的落地页）
        get("/api/dashboard", scopedToken, HttpStatus.OK);
    }

    /* ------------------------------ 测试工具 ------------------------------ */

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

    /** 造一条文件对象记录（pdf，够图表与趋势用） */
    private long insertPdfFileObject() {
        jdbcTemplate.update("INSERT INTO doc_file_object (bucket_name, object_key, original_file_name, "
                        + "stored_file_name, file_ext, content_type, file_size, upload_status, storage_type, created_by) "
                        + "VALUES ('doc-center', ?, '首页测试文件.pdf', 'dash-test.pdf', 'pdf', 'application/pdf', "
                        + "128, 1, 1, ?)", "doc/202609/twd-dash-" + System.nanoTime() + ".pdf", ADMIN_ID);
        Long id = jdbcTemplate.queryForObject("SELECT id FROM doc_file_object WHERE created_by = ? "
                + "ORDER BY id DESC LIMIT 1", Long.class, ADMIN_ID);
        return id == null ? 0L : id;
    }

    private JsonNode getDashboard(String token) {
        return get("/api/dashboard", token, HttpStatus.OK).path("data");
    }

    private List<String> labels(JsonNode array) {
        List<String> result = new java.util.ArrayList<>();
        array.forEach(item -> result.add(item.path("label").asText()));
        return result;
    }

    private long sum(JsonNode array) {
        long total = 0;
        for (JsonNode item : array) {
            total += item.path("count").asLong();
        }
        return total;
    }

    private long field(JsonNode array, String label) {
        for (JsonNode item : array) {
            if (label.equals(item.path("label").asText())) {
                return item.path("count").asLong();
            }
        }
        throw new IllegalStateException("没有这个分类：" + label);
    }

    private long sumField(JsonNode array, String field) {
        long total = 0;
        for (JsonNode item : array) {
            total += item.path(field).asLong();
        }
        return total;
    }

    /** 文档里写的环比算法：上期为 0 而本期有值记 +100%，两期都为 0 记 0% */
    private int expectedChangePercent(long current, long previous) {
        if (previous == 0) {
            return current > 0 ? 100 : 0;
        }
        return (int) Math.round((current - previous) * 100.0 / previous);
    }

    private long count(String sql, Object... args) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private String login(String username, String password) throws Exception {
        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/login",
                Map.of("username", username, "password", password), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return readTree(response.getBody()).path("data").path("token").asText();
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
        String testDocIds = "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-DASH-%')";
        jdbcTemplate.update("DELETE FROM doc_access_log WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_change_log WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM sys_oper_log WHERE biz_id IN " + testDocIds + " OR biz_id IN (-1, -2)");
        jdbcTemplate.update("DELETE FROM doc_version WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_document WHERE doc_no LIKE 'TWD-DASH-%'");
        jdbcTemplate.update("DELETE FROM doc_file_object WHERE original_file_name = '首页测试文件.pdf'");
        jdbcTemplate.update("DELETE FROM doc_permission_rule WHERE target_type = 1 AND target_id = ?", CATEGORY_ID);
        jdbcTemplate.update("DELETE FROM doc_category WHERE category_code = ?", CATEGORY_CODE);
        jdbcTemplate.update("DELETE FROM sys_role_dept_scope WHERE role_id = ?", SCOPED_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id = ?", SCOPED_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?)", ADMIN_ID, SCOPED_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id = ?", SCOPED_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id IN (?, ?)", DEPT_A_ID, DEPT_B_ID);
        // 登录日志会随本用例的登录写进去，一并清掉自己那两条
        jdbcTemplate.update("DELETE FROM sys_login_log WHERE username IN (?, ?)", ADMIN, SCOPED);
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
