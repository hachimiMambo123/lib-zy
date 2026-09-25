package com.twd.doccenter.module.document;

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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模块六（版本规则与权限规则）的本地环境接口测试：跑真实的 HTTP + MySQL + Redis 链路，
 * 覆盖版本规则的增删改与绑定校验、权限规则的集中维护（分页、增删改、目标候选项），以及权限拦截。
 *
 * <p>版本号生成的口径由 {@code VersionNumberGeneratorTest} 单独覆盖（纯单元测试，不依赖环境）。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9601 起的固定主键、编码统一带 {@code TWD_} 前缀，只增删自己造的行。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class RuleApiTest {

    /** 明文 123456 的 BCrypt 密文 */
    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    /** 测试用操作人：系统超管，跳过权限标识校验 */
    private static final long OPERATOR_ID = 9601L;
    private static final String OPERATOR = "twd_rule_operator";
    /** 测试用受限账号：只授了版本规则查看，用来验证权限规则接口与写接口被 403 拦下 */
    private static final long VIEWER_ID = 9602L;
    private static final String VIEWER = "twd_rule_viewer";

    private static final long ROLE_ID = 9601L;
    /** 初始化数据里的「版本规则」菜单（权限标识 doc:versionRule:view） */
    private static final long VERSION_RULE_MENU_ID = 202L;

    private static final long RULE_ID = 9601L;
    private static final long RULE_ID_TWO = 9602L;
    private static final long CATEGORY_ID = 9601L;
    private static final String CATEGORY_CODE = "TWD_RULE_CAT_A";
    private static final long DOCUMENT_ID = 9601L;
    private static final String DOC_NO = "TWD-RULE-DOC-001";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String operatorToken;
    private String viewerToken;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();

        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '规则测试角色', 'TWD_RULE_ROLE', 4, 1)", ROLE_ID);
        // 复用初始化数据里的「版本规则」菜单：权限标识全局唯一，不能再造一条同样标识的菜单
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                ROLE_ID, VERSION_RULE_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '规则测试操作人', 2, 1, 1)", OPERATOR_ID, OPERATOR, PASSWORD_HASH);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '规则测试只读账号', 2, 1, 0)", VIEWER_ID, VIEWER, PASSWORD_HASH);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", VIEWER_ID, ROLE_ID);

        // 一条按字母递增的测试规则 + 一条备用的数字规则
        jdbcTemplate.update("INSERT INTO doc_version_rule (id, rule_name, rule_code, rule_type, format_pattern, "
                + "initial_version, seq_length, allow_manual_input, allow_major_increment, allow_minor_increment, "
                + "sort_no, status) VALUES (?, '测试字母规则', 'TWD_RULE_ALPHA', 1, '{ALPHA}', 'A', 0, 0, 0, 0, 90, 1)",
                RULE_ID);
        jdbcTemplate.update("INSERT INTO doc_version_rule (id, rule_name, rule_code, rule_type, format_pattern, "
                + "initial_version, seq_length, allow_manual_input, allow_major_increment, allow_minor_increment, "
                + "sort_no, status) VALUES (?, '测试数字规则', 'TWD_RULE_NUMERIC', 3, '{MAJOR}.{MINOR}', '1.0', 0, "
                + "0, 1, 1, 91, 1)", RULE_ID_TWO);
        // 分类绑着第一条规则，文档绑着第二条：用于验证"被绑定不能删"
        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, "
                + "version_rule_id, status, sort_no) VALUES (?, 0, '规则测试分类', ?, ?, 1, 1)",
                CATEGORY_ID, CATEGORY_CODE, RULE_ID);
        jdbcTemplate.update("INSERT INTO doc_document (id, doc_no, doc_name, category_id, version_rule_id, "
                + "access_policy, confidentiality_level, control_level, status, version) "
                + "VALUES (?, ?, '规则测试文档', ?, ?, 2, 1, 1, 1, 0)",
                DOCUMENT_ID, DOC_NO, CATEGORY_ID, RULE_ID_TWO);

        operatorToken = login(OPERATOR, PASSWORD);
        viewerToken = login(VIEWER, PASSWORD);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    private void cleanUp() {
        jdbcTemplate.update("DELETE FROM doc_permission_rule WHERE target_type = 1 AND target_id IN "
                + "(SELECT id FROM doc_category WHERE category_code LIKE 'TWD_RULE_CAT%')");
        jdbcTemplate.update("DELETE FROM doc_permission_rule WHERE target_type = 2 AND target_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-RULE-DOC-%')");
        jdbcTemplate.update("DELETE FROM doc_document WHERE doc_no LIKE 'TWD-RULE-DOC-%'");
        jdbcTemplate.update("DELETE FROM doc_category WHERE category_code LIKE 'TWD_RULE_CAT%'");
        jdbcTemplate.update("DELETE FROM doc_version_rule WHERE rule_code LIKE 'TWD_RULE_%'");
        jdbcTemplate.update("DELETE FROM sys_role_menu WHERE role_id = ?", ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (?, ?)", OPERATOR_ID, VIEWER_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?)", OPERATOR_ID, VIEWER_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id = ?", ROLE_ID);
    }

    /* ------------------------------ 版本规则 ------------------------------ */

    @Test
    @DisplayName("版本规则：分页筛选与详情")
    void versionRulePageAndDetail() throws Exception {
        JsonNode byName = get("/api/doc/version-rules?pageNum=1&pageSize=10&ruleName=测试字母", operatorToken,
                HttpStatus.OK).path("data");
        assertThat(byName.path("total").asLong()).isEqualTo(1);
        assertThat(byName.path("records").get(0).path("ruleCode").asText()).isEqualTo("TWD_RULE_ALPHA");

        JsonNode byType = get("/api/doc/version-rules?pageNum=1&pageSize=10&ruleType=3&ruleCode=TWD_RULE",
                operatorToken, HttpStatus.OK).path("data");
        assertThat(byType.path("total").asLong()).isEqualTo(1);
        assertThat(byType.path("records").get(0).path("ruleCode").asText()).isEqualTo("TWD_RULE_NUMERIC");

        JsonNode byStatus = get("/api/doc/version-rules?pageNum=1&pageSize=10&status=0", operatorToken,
                HttpStatus.OK).path("data");
        assertThat(byStatus.path("total").asLong()).isZero();

        JsonNode detail = get("/api/doc/version-rules/" + RULE_ID_TWO, operatorToken, HttpStatus.OK).path("data");
        assertThat(detail.path("ruleType").asInt()).isEqualTo(3);
        assertThat(detail.path("allowMajorIncrement").asInt()).isEqualTo(1);

        get("/api/doc/version-rules/99999999", operatorToken, HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("版本规则新增：编码重复、正则非法、日期格式非法、手工类型未允许手工输入都被拒绝")
    void versionRuleCreateValidations() throws Exception {
        JsonNode created = post("/api/doc/version-rules", Map.of(
                "ruleName", "日期流水测试规则",
                "ruleCode", "TWD_RULE_DATE",
                "ruleType", 4,
                "formatPattern", "{DATE}-{SEQ}",
                "seqLength", 3,
                "datePattern", "yyyyMMdd",
                "sortNo", 92,
                "status", 1,
                "description", "本地测试用"), operatorToken, HttpStatus.OK);
        assertThat(created.path("data").asLong()).isPositive();

        JsonNode duplicated = post("/api/doc/version-rules", Map.of(
                "ruleName", "编码重复", "ruleCode", "TWD_RULE_ALPHA", "ruleType", 1),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(duplicated.path("message").asText()).contains("规则编码已存在");

        JsonNode badRegex = post("/api/doc/version-rules", Map.of(
                "ruleName", "正则非法", "ruleCode", "TWD_RULE_BAD_REGEX", "ruleType", 5,
                "allowManualInput", 1, "regexPattern", "[a-"), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(badRegex.path("message").asText()).contains("正则表达式不正确");

        JsonNode badDate = post("/api/doc/version-rules", Map.of(
                "ruleName", "日期格式非法", "ruleCode", "TWD_RULE_BAD_DATE", "ruleType", 4,
                "datePattern", "yyyy-YYYY-zz"), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(badDate.path("message").asText()).contains("日期格式不正确");

        JsonNode manualNotAllowed = post("/api/doc/version-rules", Map.of(
                "ruleName", "手工类型但没允许", "ruleCode", "TWD_RULE_MANUAL_BAD", "ruleType", 5),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(manualNotAllowed.path("message").asText()).contains("必须允许手工输入");

        JsonNode badCode = post("/api/doc/version-rules", Map.of(
                "ruleName", "编码非法", "ruleCode", "非法 编码", "ruleType", 1),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(badCode.path("message").asText()).contains("规则编码");
    }

    @Test
    @DisplayName("版本规则编辑与启停")
    void versionRuleUpdateAndStatus() throws Exception {
        exchange(HttpMethod.PUT, "/api/doc/version-rules/" + RULE_ID, Map.of(
                "ruleName", "改过的字母规则",
                "ruleCode", "TWD_RULE_ALPHA",
                "ruleType", 1,
                "initialVersion", "B",
                "allowManualInput", 1,
                "sortNo", 92,
                "status", 1), operatorToken, HttpStatus.OK);
        JsonNode detail = get("/api/doc/version-rules/" + RULE_ID, operatorToken, HttpStatus.OK).path("data");
        assertThat(detail.path("ruleName").asText()).isEqualTo("改过的字母规则");
        assertThat(detail.path("initialVersion").asText()).isEqualTo("B");
        assertThat(detail.path("allowManualInput").asInt()).isEqualTo(1);

        // 编码改成别的规则已在用的
        JsonNode conflict = exchange(HttpMethod.PUT, "/api/doc/version-rules/" + RULE_ID, Map.of(
                "ruleName", "改过的字母规则", "ruleCode", "TWD_RULE_NUMERIC", "ruleType", 1),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(conflict.path("message").asText()).contains("规则编码已存在");

        exchange(HttpMethod.PUT, "/api/doc/version-rules/" + RULE_ID + "/status", Map.of("status", 0),
                operatorToken, HttpStatus.OK);
        JsonNode afterDisable = get("/api/doc/version-rules/" + RULE_ID, operatorToken, HttpStatus.OK).path("data");
        assertThat(afterDisable.path("status").asInt()).isZero();

        // 停用后不再出现在下拉里（分类/文档绑定只能选启用中的规则）
        JsonNode options = get("/api/doc/version-rules/options", operatorToken, HttpStatus.OK).path("data");
        assertThat(options).noneMatch(node -> node.path("ruleCode").asText().equals("TWD_RULE_ALPHA"));
    }

    @Test
    @DisplayName("版本规则删除：被分类或文档绑定时拒绝，解绑后可删")
    void versionRuleDeleteChecksBindings() throws Exception {
        JsonNode boundByCategory = exchange(HttpMethod.DELETE, "/api/doc/version-rules/" + RULE_ID, null,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(boundByCategory.path("message").asText()).contains("分类绑定");

        JsonNode boundByDocument = exchange(HttpMethod.DELETE, "/api/doc/version-rules/" + RULE_ID_TWO, null,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(boundByDocument.path("message").asText()).contains("文档绑定");

        jdbcTemplate.update("UPDATE doc_document SET version_rule_id = NULL WHERE id = ?", DOCUMENT_ID);
        exchange(HttpMethod.DELETE, "/api/doc/version-rules/" + RULE_ID_TWO, null, operatorToken, HttpStatus.OK);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_version_rule WHERE id = ?",
                Integer.class, RULE_ID_TWO)).isZero();
    }

    /* ------------------------------ 权限规则 ------------------------------ */

    @Test
    @DisplayName("权限规则集中维护：按目标筛选、新增（分类与文档目标）、重复规则被拒")
    void permissionRulePageAndCreate() throws Exception {
        JsonNode categoryRule = post("/api/doc/permission-rules", Map.of(
                "targetType", 1, "targetId", CATEGORY_ID,
                "subjectType", 2, "subjectId", 2,
                "canView", 1, "canDownload", 1), operatorToken, HttpStatus.OK);
        long categoryRuleId = categoryRule.path("data").asLong();
        assertThat(categoryRuleId).isPositive();

        JsonNode documentRule = post("/api/doc/permission-rules", Map.of(
                "targetType", 2, "targetId", DOCUMENT_ID,
                "subjectType", 1, "subjectId", 1,
                "canView", 1, "canApprove", 1), operatorToken, HttpStatus.OK);
        long documentRuleId = documentRule.path("data").asLong();
        assertThat(documentRuleId).isPositive();

        // 不假设全库只有本用例建的两条规则（本地库里常有手工调试留下的数据）：
        // 这里只断言"刚建的两条都在列表里"，条数交给下面按目标筛的查询断言
        JsonNode page = get("/api/doc/permission-rules?pageNum=1&pageSize=100", operatorToken, HttpStatus.OK)
                .path("data");
        assertThat(page.path("records").findValuesAsText("id"))
                .contains(String.valueOf(categoryRuleId), String.valueOf(documentRuleId));

        // 按"目标类型 + 目标"筛：只应命中本用例建在自己文档上的那一条
        JsonNode documentOnly = get("/api/doc/permission-rules?pageNum=1&pageSize=100&targetType=2&targetId="
                + DOCUMENT_ID, operatorToken, HttpStatus.OK).path("data");
        assertThat(documentOnly.path("total").asLong()).isEqualTo(1);
        JsonNode row = documentOnly.path("records").get(0);
        assertThat(row.path("targetName").asText()).isEqualTo("规则测试文档");
        assertThat(row.path("targetCode").asText()).isEqualTo(DOC_NO);
        assertThat(row.path("subjectName").asText()).isEqualTo("超级管理员");
        assertThat(row.path("canApprove").asInt()).isEqualTo(1);
        assertThat(row.path("canDownload").asInt()).isZero();

        JsonNode byTarget = get("/api/doc/permission-rules?pageNum=1&pageSize=10&targetType=1&targetId="
                + CATEGORY_ID, operatorToken, HttpStatus.OK).path("data");
        assertThat(byTarget.path("total").asLong()).isEqualTo(1);

        JsonNode duplicated = post("/api/doc/permission-rules", Map.of(
                "targetType", 1, "targetId", CATEGORY_ID, "subjectType", 2, "subjectId", 2),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(duplicated.path("message").asText()).contains("已配置过权限");

        JsonNode missingTarget = post("/api/doc/permission-rules", Map.of(
                "targetType", 2, "targetId", 99999999, "subjectType", 2, "subjectId", 2),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(missingTarget.path("message").asText()).contains("文档不存在");
    }

    @Test
    @DisplayName("权限规则编辑：改动作、改主体、改目标都生效，撞唯一约束时拒绝")
    void permissionRuleUpdate() throws Exception {
        long ruleId = post("/api/doc/permission-rules", Map.of(
                "targetType", 1, "targetId", CATEGORY_ID, "subjectType", 2, "subjectId", 2, "canView", 1),
                operatorToken, HttpStatus.OK).path("data").asLong();
        long documentRuleId = post("/api/doc/permission-rules", Map.of(
                "targetType", 2, "targetId", DOCUMENT_ID, "subjectType", 3, "subjectId", OPERATOR_ID,
                "canView", 1), operatorToken, HttpStatus.OK).path("data").asLong();
        assertThat(documentRuleId).isPositive();

        // 改动作：原来只有查看，现在加上下载与发布
        Map<String, Object> update = new HashMap<>();
        update.put("targetType", 1);
        update.put("targetId", CATEGORY_ID);
        update.put("subjectType", 2);
        update.put("subjectId", 2);
        update.put("canView", 1);
        update.put("canDownload", 1);
        update.put("canPublish", 1);
        exchange(HttpMethod.PUT, "/api/doc/permission-rules/" + ruleId, update, operatorToken, HttpStatus.OK);

        JsonNode afterUpdate = get("/api/doc/permission-rules?pageNum=1&pageSize=10&targetType=1&targetId="
                + CATEGORY_ID, operatorToken, HttpStatus.OK).path("data").path("records").get(0);
        assertThat(afterUpdate.path("canDownload").asInt()).isEqualTo(1);
        assertThat(afterUpdate.path("canPublish").asInt()).isEqualTo(1);

        // 改成"文档目标 + 同一个主体"：与已存在的那条文档规则撞车
        Map<String, Object> conflict = new HashMap<>(update);
        conflict.put("targetType", 2);
        conflict.put("targetId", DOCUMENT_ID);
        conflict.put("subjectType", 3);
        conflict.put("subjectId", OPERATOR_ID);
        JsonNode conflicted = exchange(HttpMethod.PUT, "/api/doc/permission-rules/" + ruleId, conflict,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(conflicted.path("message").asText()).contains("已配置过权限");

        // 目标不存在
        Map<String, Object> badTarget = new HashMap<>(update);
        badTarget.put("targetType", 2);
        badTarget.put("targetId", 99999999);
        JsonNode badTargetResponse = exchange(HttpMethod.PUT, "/api/doc/permission-rules/" + ruleId, badTarget,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(badTargetResponse.path("message").asText()).contains("文档不存在");
    }

    @Test
    @DisplayName("权限规则删除与目标候选项")
    void permissionRuleDeleteAndTargets() throws Exception {
        long ruleId = post("/api/doc/permission-rules", Map.of(
                "targetType", 1, "targetId", CATEGORY_ID, "subjectType", 2, "subjectId", 2),
                operatorToken, HttpStatus.OK).path("data").asLong();

        JsonNode categories = get("/api/doc/permission-rules/targets?targetType=1&keyword=TWD_RULE_CAT",
                operatorToken, HttpStatus.OK).path("data");
        assertThat(categories).hasSize(1);
        assertThat(categories.get(0).path("name").asText()).isEqualTo("规则测试分类");

        JsonNode documents = get("/api/doc/permission-rules/targets?targetType=2&keyword=TWD-RULE-DOC",
                operatorToken, HttpStatus.OK).path("data");
        assertThat(documents).hasSize(1);
        assertThat(documents.get(0).path("code").asText()).isEqualTo(DOC_NO);

        JsonNode badType = get("/api/doc/permission-rules/targets?targetType=9", operatorToken,
                HttpStatus.BAD_REQUEST);
        assertThat(badType.path("message").asText()).contains("目标类型不正确");

        exchange(HttpMethod.DELETE, "/api/doc/permission-rules/" + ruleId, null, operatorToken, HttpStatus.OK);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_permission_rule WHERE id = ?",
                Integer.class, ruleId)).isZero();

        exchange(HttpMethod.DELETE, "/api/doc/permission-rules/99999999", null, operatorToken,
                HttpStatus.BAD_REQUEST);
    }

    /* ------------------------------ 权限拦截 ------------------------------ */

    @Test
    @DisplayName("权限：只有版本规则查看权限的账号读得到列表，写接口与权限规则接口一律 403")
    void writeOperationsRequirePermission() throws Exception {
        get("/api/doc/version-rules?pageNum=1&pageSize=10", viewerToken, HttpStatus.OK);
        get("/api/doc/version-rules/" + RULE_ID, viewerToken, HttpStatus.OK);
        get("/api/doc/version-rules/options", viewerToken, HttpStatus.OK);

        post("/api/doc/version-rules", Map.of("ruleName", "越权新增", "ruleCode", "TWD_NO_AUTH", "ruleType", 1),
                viewerToken, HttpStatus.FORBIDDEN);
        exchange(HttpMethod.PUT, "/api/doc/version-rules/" + RULE_ID,
                Map.of("ruleName", "越权改名", "ruleCode", "TWD_RULE_ALPHA", "ruleType", 1), viewerToken,
                HttpStatus.FORBIDDEN);
        exchange(HttpMethod.PUT, "/api/doc/version-rules/" + RULE_ID + "/status", Map.of("status", 0),
                viewerToken, HttpStatus.FORBIDDEN);
        exchange(HttpMethod.DELETE, "/api/doc/version-rules/" + RULE_ID, null, viewerToken, HttpStatus.FORBIDDEN);

        get("/api/doc/permission-rules?pageNum=1&pageSize=10", viewerToken, HttpStatus.FORBIDDEN);
        get("/api/doc/permission-rules/targets?targetType=1", viewerToken, HttpStatus.FORBIDDEN);
        post("/api/doc/permission-rules", Map.of("targetType", 1, "targetId", CATEGORY_ID, "subjectType", 2,
                "subjectId", 2), viewerToken, HttpStatus.FORBIDDEN);
    }

    /* ------------------------------- 请求方法 ------------------------------- */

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
