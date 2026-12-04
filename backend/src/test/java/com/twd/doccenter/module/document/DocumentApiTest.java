package com.twd.doccenter.module.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.mapper.DocDocumentMapper;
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
 * 模块五（文档台账与文档详情）的本地环境接口测试：跑真实 HTTP + MySQL + Redis，
 * 覆盖台账筛选与可见性、文档增删改与状态流转、版本上传/发布/回滚、扩展字段值、
 * 标签绑定与删除保护、变更日志留痕。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9501 起的固定主键、编号统一带 {@code TWD-DOC-} 前缀。
 * 可见性用例会新建一个"本部门"数据范围的角色与账号，验证"别人的文档看不见"。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class DocumentApiTest {

    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    /** 系统超管：建文档、发布、回滚都用它 */
    private static final long OPERATOR_ID = 9501L;
    private static final String OPERATOR = "twd_doc_operator";
    /** 本部门数据范围的账号：验证可见性（本部门的文档看得见，别的部门看不见） */
    private static final long DEPT_USER_ID = 9502L;
    private static final String DEPT_USER = "twd_doc_dept_user";
    /** 只读账号（无文档权限） */
    private static final long VIEWER_ID = 9503L;
    private static final String VIEWER = "twd_doc_viewer";

    private static final long ROLE_ID = 9501L;
    private static final long VIEWER_ROLE_ID = 9502L;
    /** 初始化数据里的「文档台账」菜单（权限标识 doc:document:view），授权给只读角色 */
    private static final long DOC_MENU_ID = 204L;

    /** 分类：技术部用的与别的部门用的各一个 */
    private static final long CATEGORY_ID = 9501L;
    private static final String CATEGORY_CODE = "TWD_DOC_CAT";
    private static final long OTHER_CATEGORY_ID = 9502L;
    private static final String OTHER_CATEGORY_CODE = "TWD_DOC_CAT_OTHER";

    private static final long ROOT_DEPT_ID = 9501L;
    private static final long DEPT_A_ID = 9502L;
    private static final long DEPT_B_ID = 9503L;

    private static final long DOCUMENT_ID = 9501L;
    private static final String DOC_NO = "TWD-DOC-001";
    private static final long OTHER_DEPT_DOCUMENT_ID = 9502L;
    private static final String OTHER_DEPT_DOC_NO = "TWD-DOC-002";
    private static final long CHILD_DOCUMENT_ID = 9503L;
    private static final String CHILD_DOC_NO = "TWD-DOC-003";

    private static final long TAG_ID = 9501L;
    private static final String TAG_NAME = "TWD-DOC-重点";
    private static final long FIELD_ID = 9501L;
    private static final String FIELD_CODE = "twdDocField";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DocDocumentMapper documentMapper;

    private String operatorToken;
    private String deptUserToken;
    private String viewerToken;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();

        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, 0, '文档测试总公司', 'TWD_DOC_HQ', 1, 1)", ROOT_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, ?, '文档测试甲部门', 'TWD_DOC_A', 1, 1)", DEPT_A_ID, ROOT_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, ?, '文档测试乙部门', 'TWD_DOC_B', 2, 1)", DEPT_B_ID, ROOT_DEPT_ID);

        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '文档测试角色', 'TWD_DOC_ROLE', 2, 1)", ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '文档只读角色', 'TWD_DOC_VIEWER', 2, 1)", VIEWER_ROLE_ID);

        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '文档测试超管', ?, 1, 1)", OPERATOR_ID, OPERATOR, PASSWORD_HASH, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '甲部门用户', ?, 1, 0)", DEPT_USER_ID, DEPT_USER, PASSWORD_HASH, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '文档只读用户', ?, 1, 0)", VIEWER_ID, VIEWER, PASSWORD_HASH, DEPT_A_ID);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", DEPT_USER_ID, ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", VIEWER_ID, VIEWER_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)", ROLE_ID, DOC_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                VIEWER_ROLE_ID, DOC_MENU_ID);

        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, 0, '文档测试分类', ?, 1, 1)", CATEGORY_ID, CATEGORY_CODE);
        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, 0, '文档测试分类二', ?, 1, 2)", OTHER_CATEGORY_ID, OTHER_CATEGORY_CODE);
        jdbcTemplate.update("INSERT INTO doc_category_field (id, category_id, field_code, field_name, field_type, "
                + "is_required, is_searchable, sort_no, options_json, status) "
                + "VALUES (?, ?, ?, '测试扩展字段', 4, 0, 1, 1, '[\"甲\",\"乙\"]', 1)",
                FIELD_ID, CATEGORY_ID, FIELD_CODE);
        jdbcTemplate.update("INSERT INTO doc_tag (id, tag_name, color) VALUES (?, ?, '#f56c6c')", TAG_ID, TAG_NAME);

        operatorToken = login(OPERATOR, PASSWORD);
        deptUserToken = login(DEPT_USER, PASSWORD);
        viewerToken = login(VIEWER, PASSWORD);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    private void cleanUp() {
        jdbcTemplate.update("DELETE FROM doc_change_log WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-DOC-%') "
                + "OR JSON_UNQUOTE(JSON_EXTRACT(before_json, '$.docNo')) LIKE 'TWD-DOC-%'");
        jdbcTemplate.update("DELETE FROM doc_access_log WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-DOC-%')");
        jdbcTemplate.update("DELETE FROM doc_permission_rule WHERE target_type = 2 AND target_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-DOC-%')");
        jdbcTemplate.update("DELETE FROM doc_document_ext WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-DOC-%')");
        jdbcTemplate.update("DELETE FROM doc_document_tag WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-DOC-%')");
        jdbcTemplate.update("DELETE FROM doc_version WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-DOC-%')");
        jdbcTemplate.update("DELETE FROM doc_document WHERE doc_no LIKE 'TWD-DOC-%'");
        jdbcTemplate.update("DELETE FROM doc_category_field WHERE field_code = ?", FIELD_CODE);
        jdbcTemplate.update("DELETE FROM doc_category WHERE category_code LIKE 'TWD_DOC_CAT%'");
        jdbcTemplate.update("DELETE FROM doc_tag WHERE tag_name = ?", TAG_NAME);
        jdbcTemplate.update("DELETE FROM sys_role_menu WHERE role_id IN (?, ?)", ROLE_ID, VIEWER_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (?, ?)", DEPT_USER_ID, VIEWER_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?, ?)", OPERATOR_ID, DEPT_USER_ID, VIEWER_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id IN (?, ?)", ROLE_ID, VIEWER_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id IN (?, ?, ?)", DEPT_A_ID, DEPT_B_ID, ROOT_DEPT_ID);
    }

    /* ------------------------------ 台账与可见性 ------------------------------ */

    @Test
    @DisplayName("台账：超管看得见全部，本部门范围的账号只看得见本部门与自己的文档")
    void ledgerVisibility() throws Exception {
        long visibleDocId = createDocument(DOC_NO, "本部门文档", DEPT_A_ID, CATEGORY_ID);
        long otherDocId = createDocument(OTHER_DEPT_DOC_NO, "乙部门文档", DEPT_B_ID, CATEGORY_ID);

        // 按编号前缀限定范围：本地库里还可能有别的演示文档，不能断言全表条数
        JsonNode adminPage = queryLedger(operatorToken, Map.of("pageNum", 1, "pageSize", 20, "docNo", "TWD-DOC-"));
        assertThat(adminPage.path("total").asLong()).isEqualTo(2);

        // 甲部门账号：数据范围是本部门，只能看见甲部门的文档
        JsonNode deptPage = queryLedger(deptUserToken, Map.of("pageNum", 1, "pageSize", 20, "docNo", "TWD-DOC-"));
        assertThat(deptPage.path("total").asLong()).isEqualTo(1);
        assertThat(deptPage.path("records").get(0).path("id").asLong()).isEqualTo(visibleDocId);

        // 看不见的文档：详情按不存在处理，不泄露它的存在
        get("/api/doc/documents/" + otherDocId, deptUserToken, HttpStatus.NOT_FOUND);

        // 按编号与扩展字段筛选
        jdbcTemplate.update("INSERT INTO doc_document_ext (document_id, field_id, field_value) VALUES (?, ?, '甲')",
                visibleDocId, FIELD_ID);
        Map<String, Object> extQuery = new HashMap<>();
        extQuery.put("pageNum", 1);
        extQuery.put("pageSize", 20);
        extQuery.put("extFilters", List.of(Map.of("fieldCode", FIELD_CODE, "value", "甲")));
        JsonNode byExt = queryLedger(operatorToken, extQuery);
        assertThat(byExt.path("total").asLong()).isEqualTo(1);
        assertThat(byExt.path("records").get(0).path("extValues").size()).isEqualTo(1);

        JsonNode byDocNo = queryLedger(operatorToken, Map.of("pageNum", 1, "pageSize", 20, "docNo", "TWD-DOC-002"));
        assertThat(byDocNo.path("total").asLong()).isEqualTo(1);
    }

    /* ------------------------------ 文档 CRUD ------------------------------ */

    @Test
    @DisplayName("新增文档：编号唯一、关联对象必须存在、初始为草稿")
    void createDocumentValidations() throws Exception {
        long docId = createDocument(DOC_NO, "新增文档", DEPT_A_ID, CATEGORY_ID);
        JsonNode detail = get("/api/doc/documents/" + docId, operatorToken, HttpStatus.OK).path("data");
        assertThat(detail.path("status").asInt()).isEqualTo(1);
        assertThat(detail.path("docNo").asText()).isEqualTo(DOC_NO);
        assertThat(detail.path("categoryName").asText()).isEqualTo("文档测试分类");

        Map<String, Object> duplicate = baseDocumentRequest(OTHER_DEPT_DOC_NO, "编号重复", DEPT_A_ID, CATEGORY_ID);
        duplicate.put("docNo", DOC_NO);
        JsonNode duplicated = post("/api/doc/documents", duplicate, operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(duplicated.path("message").asText()).contains("文档编号已存在");

        Map<String, Object> badCategory = baseDocumentRequest(OTHER_DEPT_DOC_NO, "分类不存在", DEPT_A_ID, 99999999L);
        JsonNode badCategoryResponse = post("/api/doc/documents", badCategory, operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(badCategoryResponse.path("message").asText()).contains("分类不存在");

        Map<String, Object> missingName = baseDocumentRequest(OTHER_DEPT_DOC_NO, null, DEPT_A_ID, CATEGORY_ID);
        JsonNode missingNameResponse = post("/api/doc/documents", missingName, operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(missingNameResponse.path("message").asText()).contains("请输入文档名称");
    }

    @Test
    @DisplayName("状态流转：草稿→作废→重新启用；已发布才能归档；非法流转被拒绝")
    void statusTransitions() throws Exception {
        long docId = createDocument(DOC_NO, "状态流转文档", DEPT_A_ID, CATEGORY_ID);

        // 草稿不能归档
        JsonNode archiveDraft = exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/archive", null,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(archiveDraft.path("message").asText()).contains("只有已发布");

        // 草稿 → 作废 → 重新启用
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/void", Map.of("reason", "测试作废"),
                operatorToken, HttpStatus.OK);
        assertThat(documentStatus(docId)).isEqualTo(4);
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/enable", null, operatorToken, HttpStatus.OK);
        assertThat(documentStatus(docId)).isEqualTo(3);

        // 已发布可以归档，归档后可以重新启用
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/archive", null, operatorToken, HttpStatus.OK);
        assertThat(documentStatus(docId)).isEqualTo(5);
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/enable", null, operatorToken, HttpStatus.OK);
        assertThat(documentStatus(docId)).isEqualTo(3);

        // 变更日志按字典类型写：作废记 VOID、归档也记 VOID（说明里区分）、重新启用记 UPDATE_META
        List<String> changeTypes = jdbcTemplate.queryForList("SELECT change_type FROM doc_change_log "
                + "WHERE document_id = ? ORDER BY id", String.class, docId);
        assertThat(changeTypes).containsExactly("CREATE_DOC", "VOID", "UPDATE_META", "VOID", "UPDATE_META");
    }

    @Test
    @DisplayName("删除文档：只有草稿能删，有下级文档时拒绝，删除后清理版本与扩展字段")
    void deleteDocument() throws Exception {
        long docId = createDocument(DOC_NO, "可删草稿", DEPT_A_ID, CATEGORY_ID);
        long childId = createDocument(CHILD_DOC_NO, "下级文档", DEPT_A_ID, CATEGORY_ID);
        jdbcTemplate.update("UPDATE doc_document SET parent_document_id = ? WHERE id = ?", docId, childId);

        JsonNode blocked = exchange(HttpMethod.DELETE, "/api/doc/documents/" + docId, null, operatorToken,
                HttpStatus.BAD_REQUEST);
        assertThat(blocked.path("message").asText()).contains("下级文档");

        jdbcTemplate.update("UPDATE doc_document SET parent_document_id = NULL WHERE id = ?", childId);
        exchange(HttpMethod.DELETE, "/api/doc/documents/" + docId, null, operatorToken, HttpStatus.OK);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_document WHERE id = ?",
                Integer.class, docId)).isZero();

        JsonNode deleteLogPage = get("/api/log/doc-change-logs?pageNum=1&pageSize=20&docNo=" + DOC_NO,
                operatorToken, HttpStatus.OK).path("data");
        JsonNode deleteLog = deleteLogPage.path("records").get(0);
        assertThat(deleteLogPage.path("total").asLong()).isEqualTo(1);
        assertThat(deleteLog.path("docNo").asText()).isEqualTo(DOC_NO);
        assertThat(deleteLog.path("docName").asText()).isEqualTo("可删草稿");
        assertThat(deleteLog.path("beforeJson").asText()).contains("可删草稿");

        // 已发布的文档不能删
        long publishedId = createDocument(OTHER_DEPT_DOC_NO, "已发布文档", DEPT_A_ID, CATEGORY_ID);
        jdbcTemplate.update("UPDATE doc_document SET status = 3 WHERE id = ?", publishedId);
        JsonNode publishedDelete = exchange(HttpMethod.DELETE, "/api/doc/documents/" + publishedId, null,
                operatorToken, HttpStatus.FORBIDDEN);
        assertThat(publishedDelete.path("message").asText()).contains("只有草稿状态的文档才能删除");
    }

    /* ------------------------------ 版本管理 ------------------------------ */

    @Test
    @DisplayName("版本：上传按规则生成版本号、发布设为当前版本、回滚生成新版本且序号递增")
    void versionLifecycle() throws Exception {
        long docId = createDocument(DOC_NO, "版本测试文档", DEPT_A_ID, CATEGORY_ID);
        long fileId = insertFileObject();

        // 第一次上传：没有历史版本，用默认规则（主次版本递增）的初始版本 1.0
        long firstVersionId = uploadVersion(docId, fileId, null, null);
        JsonNode firstVersion = versionRow(docId, firstVersionId);
        assertThat(firstVersion.path("versionNo").asText()).isEqualTo("1.0");
        assertThat(firstVersion.path("versionType").asInt()).isEqualTo(1);
        assertThat(firstVersion.path("fileUploadStatus").asInt()).isEqualTo(2);

        // 发布：设为当前版本并回写文档
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/versions/" + firstVersionId + "/publish", null,
                operatorToken, HttpStatus.OK);
        JsonNode detail = get("/api/doc/documents/" + docId, operatorToken, HttpStatus.OK).path("data");
        assertThat(detail.path("latestVersionNo").asText()).isEqualTo("1.0");
        assertThat(detail.path("currentVersionId").asLong()).isEqualTo(firstVersionId);
        assertThat(detail.path("status").asInt()).isEqualTo(3);

        // 第二次上传：在同一文档内递增为 1.1
        long secondVersionId = uploadVersion(docId, fileId, null, null);
        assertThat(versionRow(docId, secondVersionId).path("versionNo").asText()).isEqualTo("1.1");
        assertThat(versionRow(docId, secondVersionId).path("versionType").asInt()).isEqualTo(2);

        // 回滚：由 1.0 生成一个新版本（递增为 1.2、类型为回滚生成版），不覆盖历史版本
        JsonNode rollback = post("/api/doc/documents/" + docId + "/versions/" + firstVersionId + "/rollback",
                Map.of("changeSummary", "回滚测试"), operatorToken, HttpStatus.OK);
        long rollbackVersionId = rollback.path("data").asLong();
        JsonNode rollbackVersion = versionRow(docId, rollbackVersionId);
        assertThat(rollbackVersion.path("versionNo").asText()).isEqualTo("1.2");
        assertThat(rollbackVersion.path("versionType").asInt()).isEqualTo(3);
        assertThat(rollbackVersion.path("fileId").asLong()).isEqualTo(fileId);

        // 当前版本仍然只有一条
        Integer currentCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_version "
                + "WHERE document_id = ? AND is_current = 1", Integer.class, docId);
        assertThat(currentCount).isEqualTo(1);

        // 手工输入版本号：默认规则不允许，接口给出明确原因
        JsonNode manualRejected = post("/api/doc/documents/" + docId + "/versions",
                Map.of("fileId", fileId, "versionNo", "自定义版本"), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(manualRejected.path("message").asText()).contains("不允许手工输入");
    }

    /* --------------------------- 扩展字段与标签 --------------------------- */

    @Test
    @DisplayName("扩展字段值：下拉必须命中选项，值可保存与清空；标签可绑定与解绑")
    void extFieldsAndTags() throws Exception {
        long docId = createDocument(DOC_NO, "扩展字段文档", DEPT_A_ID, CATEGORY_ID);

        JsonNode fields = get("/api/doc/documents/" + docId + "/ext-fields", operatorToken, HttpStatus.OK)
                .path("data");
        assertThat(fields).hasSize(1);
        assertThat(fields.get(0).path("fieldCode").asText()).isEqualTo(FIELD_CODE);

        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/ext-fields",
                Map.of(String.valueOf(FIELD_ID), "甲"), operatorToken, HttpStatus.OK);
        JsonNode afterSave = get("/api/doc/documents/" + docId + "/ext-fields", operatorToken, HttpStatus.OK)
                .path("data");
        assertThat(afterSave.get(0).path("value").asText()).isEqualTo("甲");

        // 不在可选项里的值被拒绝
        JsonNode invalid = exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/ext-fields",
                Map.of(String.valueOf(FIELD_ID), "丙"), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(invalid.path("message").asText()).contains("不在可选项里");

        // 传空值清空那一行
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/ext-fields",
                Map.of(String.valueOf(FIELD_ID), ""), operatorToken, HttpStatus.OK);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_document_ext WHERE document_id = ?",
                Integer.class, docId)).isZero();

        // 标签绑定与解绑
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/tags", Map.of("tagIds", List.of(TAG_ID)),
                operatorToken, HttpStatus.OK);
        JsonNode detail = get("/api/doc/documents/" + docId, operatorToken, HttpStatus.OK).path("data");
        assertThat(detail.path("tags").size()).isEqualTo(1);
        assertThat(detail.path("tags").get(0).path("tagName").asText()).isEqualTo(TAG_NAME);

        // 标签还有文档在用 → 不能删
        JsonNode tagInUse = exchange(HttpMethod.DELETE, "/api/doc/tags/" + TAG_ID, null, operatorToken,
                HttpStatus.BAD_REQUEST);
        assertThat(tagInUse.path("message").asText()).contains("已被 1 份文档使用");

        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/tags", Map.of("tagIds", List.of()),
                operatorToken, HttpStatus.OK);
        exchange(HttpMethod.DELETE, "/api/doc/tags/" + TAG_ID, null, operatorToken, HttpStatus.OK);
    }

    /* ------------------------------ 权限与审计 ------------------------------ */

    @Test
    @DisplayName("权限：只读账号能看台账与详情但写接口 403；审计日志页签能读到变更与访问日志")
    void permissionsAndLogs() throws Exception {
        long docId = createDocument(DOC_NO, "权限测试文档", DEPT_A_ID, CATEGORY_ID);

        get("/api/doc/documents/" + docId, viewerToken, HttpStatus.OK);
        get("/api/doc/categories/" + CATEGORY_ID + "/fields", viewerToken, HttpStatus.OK);
        post("/api/doc/documents", baseDocumentRequest(OTHER_DEPT_DOC_NO, "越权新增", DEPT_A_ID, CATEGORY_ID),
                viewerToken, HttpStatus.FORBIDDEN);
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId, baseDocumentRequest(DOC_NO, "越权改名",
                DEPT_A_ID, CATEGORY_ID), viewerToken, HttpStatus.FORBIDDEN);
        exchange(HttpMethod.PUT, "/api/doc/documents/" + docId + "/void", null, viewerToken, HttpStatus.FORBIDDEN);
        exchange(HttpMethod.DELETE, "/api/doc/documents/" + docId, null, viewerToken, HttpStatus.FORBIDDEN);
        post("/api/doc/tags", Map.of("tagName", "越权标签"), viewerToken, HttpStatus.FORBIDDEN);

        JsonNode changeLogs = get("/api/doc/documents/" + docId + "/logs/change", viewerToken, HttpStatus.OK)
                .path("data");
        assertThat(changeLogs.size()).isGreaterThanOrEqualTo(1);
        assertThat(changeLogs.get(0).path("changeType").asText()).isEqualTo("CREATE_DOC");
        JsonNode accessLogs = get("/api/doc/documents/" + docId + "/logs/access", viewerToken, HttpStatus.OK)
                .path("data");
        assertThat(accessLogs.isArray()).isTrue();
    }

    /* ------------------------------- 乐观锁 ------------------------------- */

    @Test
    @DisplayName("乐观锁：拿旧版本号更新 doc_document 影响 0 行，重新读取后才能改（@Version 已生效）")
    void docDocumentRejectsStaleUpdate() {
        long docId = createDocument("TWD-DOC-VERSION", "乐观锁测试文档", ROOT_DEPT_ID, CATEGORY_ID);
        DocDocument loaded = documentMapper.selectById(docId);
        assertThat(loaded.getVersion()).isZero();

        // 模拟"另一个请求先改了这条文档"：直接改库并把版本号 +1
        jdbcTemplate.update("UPDATE doc_document SET doc_name = ?, version = version + 1 WHERE id = ?",
                "别人先改的名字", docId);

        // 没有 @Version 时这句会成功（后写覆盖先写）；带上注解后必须被拦住
        DocDocument stale = new DocDocument();
        stale.setId(docId);
        stale.setDocName("我改的名字");
        stale.setVersion(loaded.getVersion());
        assertThat(documentMapper.updateById(stale)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT doc_name FROM doc_document WHERE id = ?",
                String.class, docId)).isEqualTo("别人先改的名字");

        // 重新读到新版本号后可以正常更新，且版本号随之 +1
        DocDocument fresh = documentMapper.selectById(docId);
        DocDocument retry = new DocDocument();
        retry.setId(docId);
        retry.setDocName("刷新后改的名字");
        retry.setVersion(fresh.getVersion());
        assertThat(documentMapper.updateById(retry)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT version FROM doc_document WHERE id = ?",
                Long.class, docId)).isEqualTo(fresh.getVersion() + 1);
    }

    /* ------------------------------- 请求方法 ------------------------------- */

    private long createDocument(String docNo, String docName, Long deptId, Long categoryId) {
        Map<String, Object> body = baseDocumentRequest(docNo, docName, deptId, categoryId);
        return post("/api/doc/documents", body, operatorToken, HttpStatus.OK).path("data").asLong();
    }

    private Map<String, Object> baseDocumentRequest(String docNo, String docName, Long deptId, Long categoryId) {
        Map<String, Object> body = new HashMap<>();
        if (docNo != null) {
            body.put("docNo", docNo);
        }
        if (docName != null) {
            body.put("docName", docName);
        }
        body.put("categoryId", categoryId);
        body.put("deptId", deptId);
        body.put("ownerUserId", OPERATOR_ID);
        body.put("accessPolicy", 1);
        return body;
    }

    private long uploadVersion(long documentId, long fileId, String versionNo, String changeSummary) {
        Map<String, Object> body = new HashMap<>();
        body.put("fileId", fileId);
        if (versionNo != null) {
            body.put("versionNo", versionNo);
        }
        if (changeSummary != null) {
            body.put("changeSummary", changeSummary);
        }
        return post("/api/doc/documents/" + documentId + "/versions", body, operatorToken, HttpStatus.OK)
                .path("data").asLong();
    }

    private JsonNode versionRow(long documentId, long versionId) throws Exception {
        JsonNode versions = get("/api/doc/documents/" + documentId + "/versions", operatorToken, HttpStatus.OK)
                .path("data");
        for (JsonNode version : versions) {
            if (version.path("id").asLong() == versionId) {
                return version;
            }
        }
        throw new IllegalStateException("版本不存在：" + versionId);
    }

    private JsonNode queryLedger(String token, Map<String, ?> body) {
        return post("/api/doc/documents/query", body, token, HttpStatus.OK).path("data");
    }

    private int documentStatus(long documentId) {
        Integer status = jdbcTemplate.queryForObject("SELECT status FROM doc_document WHERE id = ?",
                Integer.class, documentId);
        return status == null ? -1 : status;
    }

    /** 造一条文件对象记录（文件服务负责真正的上传，这里只要能建出版本即可） */
    private long insertFileObject() {
        jdbcTemplate.update("INSERT INTO doc_file_object (bucket_name, object_key, original_file_name, "
                + "stored_file_name, file_ext, content_type, file_size, upload_status, storage_type, created_by) "
                + "VALUES ('doc-center', ?, '测试版本文件.pdf', 'test-version.pdf', 'pdf', 'application/pdf', "
                + "128, 1, 1, ?)", "doc/202609/twd-test-" + System.nanoTime() + ".pdf", OPERATOR_ID);
        Long id = jdbcTemplate.queryForObject("SELECT id FROM doc_file_object WHERE created_by = ? "
                + "ORDER BY id DESC LIMIT 1", Long.class, OPERATOR_ID);
        return id == null ? 0L : id;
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
