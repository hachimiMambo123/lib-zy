package com.twd.doccenter.module.open;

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
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模块十（开放接口）的本地环境接口测试：跑真实 HTTP + MySQL + Redis + MinIO，覆盖
 * 免登录可调、分类树只含启用分类与可搜索字段（含继承）、结果过滤（只返回已发布且当前版本原文件
 * 上传成功的文档）、组合筛选（分类编码/编号/名称/自定义字段）、分页默认与上限、
 * 临时链接可用与可预览格式判定、以及"开放接口不写访问日志"这条口径。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380 / MinIO 9000），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9801 起的固定主键、文档编号统一带 {@code TWD-OPEN-} 前缀。
 * 其中"已发布但当前版本文件上传失败"与"已发布但没有版本"两种文档用 SQL 直接造——它们是
 * 需求 M11-004 要挡掉的情况，正常流程走不出来。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class OpenApiApiTest {

    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    private static final long ADMIN_ID = 9801L;
    private static final String ADMIN = "twd_open_admin";
    private static final long DEPT_ID = 9801L;

    private static final long CATEGORY_ID = 9801L;
    private static final String CATEGORY_CODE = "TWD_OPEN_CAT";
    private static final long CHILD_CATEGORY_ID = 9802L;
    private static final String CHILD_CATEGORY_CODE = "TWD_OPEN_CHILD";
    private static final long DISABLED_CATEGORY_ID = 9803L;
    private static final String DISABLED_CATEGORY_CODE = "TWD_OPEN_DISABLED";

    /** 父分类上的可搜索字段（子分类要继承到它） */
    private static final long PARENT_FIELD_ID = 9801L;
    private static final String PARENT_FIELD_CODE = "twdOpenScope";
    /** 子分类本级的可搜索字段 */
    private static final long CHILD_FIELD_ID = 9802L;
    private static final String CHILD_FIELD_CODE = "twdOpenStage";
    /** 不可搜索的字段（分类树里不出现） */
    private static final long PRIVATE_FIELD_ID = 9803L;
    private static final String PRIVATE_FIELD_CODE = "twdOpenPrivate";
    /** 停用的字段（分类树里不出现） */
    private static final long DISABLED_FIELD_ID = 9804L;
    private static final String DISABLED_FIELD_CODE = "twdOpenDisabled";

    private static final String DOC_PUBLISHED_NO = "TWD-OPEN-001";
    private static final String DOC_ZIP_NO = "TWD-OPEN-002";
    private static final String DOC_DRAFT_NO = "TWD-OPEN-003";
    private static final String DOC_BAD_FILE_NO = "TWD-OPEN-004";
    private static final String DOC_NO_VERSION_NO = "TWD-OPEN-005";
    private static final String DOC_VOIDED_NO = "TWD-OPEN-006";

    private static final String TXT_CONTENT = "TWD 开放接口测试内容\n模块十：组合查询已发布文档\n";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String adminToken;
    /** 通过接口建出来的文档ID（清理与筛选用） */
    private long publishedDocId;
    private long zipDocId;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();

        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, 0, '开放接口测试部门', 'TWD_OPEN_DEPT', 1, 1)", DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '开放接口测试超管', ?, 1, 1)", ADMIN_ID, ADMIN, PASSWORD_HASH, DEPT_ID);

        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, 0, '开放接口测试分类', ?, 1, 1)", CATEGORY_ID, CATEGORY_CODE);
        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, ?, '开放接口测试子分类', ?, 1, 1)", CHILD_CATEGORY_ID, CATEGORY_ID,
                CHILD_CATEGORY_CODE);
        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, 0, '开放接口停用分类', ?, 0, 2)", DISABLED_CATEGORY_ID, DISABLED_CATEGORY_CODE);

        insertField(PARENT_FIELD_ID, CATEGORY_ID, PARENT_FIELD_CODE, "适用范围", 4, 1, 1, "[\"甲部\",\"乙部\"]");
        insertField(CHILD_FIELD_ID, CHILD_CATEGORY_ID, CHILD_FIELD_CODE, "阶段", 1, 1, 1, null);
        insertField(PRIVATE_FIELD_ID, CHILD_CATEGORY_ID, PRIVATE_FIELD_CODE, "内部备注", 1, 0, 1, null);
        insertField(DISABLED_FIELD_ID, CHILD_CATEGORY_ID, DISABLED_FIELD_CODE, "停用字段", 1, 1, 0, null);

        adminToken = login(ADMIN, PASSWORD);

        // ① 已发布 + 当前版本原文件上传成功（文本，可预览）→ 应返回
        publishedDocId = createDocumentViaApi(DOC_PUBLISHED_NO, "开放接口测试文档一", CHILD_CATEGORY_ID);
        long txtFileId = uploadFile("twd-open-一.txt", TXT_CONTENT.getBytes(StandardCharsets.UTF_8), "text/plain");
        long txtVersionId = uploadVersion(publishedDocId, txtFileId);
        exchange(HttpMethod.PUT, "/api/doc/documents/" + publishedDocId + "/versions/" + txtVersionId + "/publish",
                null, adminToken, HttpStatus.OK);
        jdbcTemplate.update("INSERT INTO doc_document_ext (document_id, field_id, field_value) VALUES (?, ?, '甲部')",
                publishedDocId, PARENT_FIELD_ID);
        jdbcTemplate.update("INSERT INTO doc_document_ext (document_id, field_id, field_value) VALUES (?, ?, '下料')",
                publishedDocId, CHILD_FIELD_ID);

        // ② 已发布 + 原文件是 zip（不可在线预览）→ 应返回，但 previewUrl 为空
        zipDocId = createDocumentViaApi(DOC_ZIP_NO, "开放接口测试文档二", CATEGORY_ID);
        long zipFileId = uploadFile("twd-open-二.zip", new byte[]{0x50, 0x4B, 0x03, 0x04, 0x00},
                "application/zip");
        long zipVersionId = uploadVersion(zipDocId, zipFileId);
        exchange(HttpMethod.PUT, "/api/doc/documents/" + zipDocId + "/versions/" + zipVersionId + "/publish",
                null, adminToken, HttpStatus.OK);

        // ③ 草稿文档 → 不返回
        createDocumentViaApi(DOC_DRAFT_NO, "开放接口测试文档三", CATEGORY_ID);

        // ④ 已发布但当前版本的文件上传失败（正常流程走不出来，SQL 直造）→ 不返回
        long badDocId = createDocumentViaApi(DOC_BAD_FILE_NO, "开放接口测试文档四", CATEGORY_ID);
        long badFileId = uploadFile("twd-open-四.txt", new byte[]{0x61}, "text/plain");
        jdbcTemplate.update("INSERT INTO doc_version (document_id, version_no, version_seq, version_type, status, "
                        + "file_id, file_upload_status, file_upload_error, is_current, approval_status, created_by) "
                        + "VALUES (?, 'V1.0', 1, 1, 1, ?, 3, '上传中断', 1, 0, ?)",
                badDocId, badFileId, ADMIN_ID);
        Long badVersionId = jdbcTemplate.queryForObject("SELECT id FROM doc_version WHERE document_id = ? "
                + "ORDER BY id DESC LIMIT 1", Long.class, badDocId);
        jdbcTemplate.update("UPDATE doc_document SET status = 3, current_version_id = ?, latest_version_no = 'V1.0' "
                + "WHERE id = ?", badVersionId, badDocId);

        // ⑤ 已发布但没有版本 → 不返回
        long noVersionDocId = createDocumentViaApi(DOC_NO_VERSION_NO, "开放接口测试文档五", CATEGORY_ID);
        jdbcTemplate.update("UPDATE doc_document SET status = 3 WHERE id = ?", noVersionDocId);

        // ⑥ 已作废的文档 → 不返回
        long voidedDocId = createDocumentViaApi(DOC_VOIDED_NO, "开放接口测试文档六", CATEGORY_ID);
        exchange(HttpMethod.PUT, "/api/doc/documents/" + voidedDocId + "/void", Map.of("reason", "测试作废"),
                adminToken, HttpStatus.OK);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    /* ------------------------------ 免登录与分类树 ------------------------------ */

    @Test
    @DisplayName("开放接口免登录可调：不带令牌能查分类树与文档，而内部接口仍要登录")
    void openApiRequiresNoToken() {
        get("/open/api/categories", null, HttpStatus.OK);
        get("/open/api/documents?pageNum=1&pageSize=10", null, HttpStatus.OK);
        // 对照：同样的查询走内部接口，没令牌就是 401
        get("/api/doc/documents/query", null, HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("开放分类树：只含启用分类，每类带上可搜索字段（本级在前、含继承），停用/不可搜索字段不出现")
    void openCategoryTree() throws Exception {
        JsonNode tree = get("/open/api/categories", null, HttpStatus.OK).path("data");
        assertThat(tree.isArray()).isTrue();

        JsonNode parent = findCategory(tree, CATEGORY_CODE);
        assertThat(parent).isNotNull();
        assertThat(fieldCodes(parent.path("searchableFields"))).containsExactly(PARENT_FIELD_CODE);

        JsonNode child = findCategory(tree, CHILD_CATEGORY_CODE);
        assertThat(child).isNotNull();
        // 本级字段在前，父分类继承来的在后；不可搜索与停用的字段都不出现
        assertThat(fieldCodes(child.path("searchableFields")))
                .containsExactly(CHILD_FIELD_CODE, PARENT_FIELD_CODE);
        JsonNode parentField = child.path("searchableFields").get(1);
        assertThat(parentField.path("fieldName").asText()).isEqualTo("适用范围");
        assertThat(parentField.path("fieldType").asInt()).isEqualTo(4);
        assertThat(parentField.path("options").size()).isEqualTo(2);

        // 停用分类整棵不出现
        assertThat(findCategory(tree, DISABLED_CATEGORY_CODE)).isNull();
    }

    /* ------------------------------ 结果过滤 ------------------------------ */

    @Test
    @DisplayName("结果过滤：只返回未删除且状态已发布、当前版本原文件上传成功的文档")
    void onlyPublishedDocumentsWithUsableFile() throws Exception {
        JsonNode page = get("/open/api/documents?pageNum=1&pageSize=100", null, HttpStatus.OK).path("data");
        List<String> docNos = new java.util.ArrayList<>();
        page.path("records").forEach(record -> docNos.add(record.path("docNo").asText()));
        // 本地库里还有别的已发布文档（各模块的自测数据），因此只断言测试数据里合格的那两篇在、不合格的都不在
        assertThat(docNos).contains(DOC_PUBLISHED_NO, DOC_ZIP_NO);
        assertThat(docNos).doesNotContain(DOC_DRAFT_NO, DOC_BAD_FILE_NO, DOC_NO_VERSION_NO, DOC_VOIDED_NO);

        // 顺带确认过滤条件真的作用在"当前版本的文件上传状态"上：库里那条失败版本的文档确实存在
        Integer badDocuments = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_document "
                + "WHERE doc_no = ? AND status = 3", Integer.class, DOC_BAD_FILE_NO);
        assertThat(badDocuments).isEqualTo(1);
    }

    @Test
    @DisplayName("返回内容：基础信息 + 当前版本 + 扩展字段 + 临时链接，可预览格式才有预览链接")
    void returnedFieldsAndLinks() throws Exception {
        JsonNode page = post("/open/api/documents/query", Map.of("pageNum", 1, "pageSize", 10,
                "docNo", DOC_PUBLISHED_NO), null, HttpStatus.OK).path("data");
        assertThat(page.path("total").asLong()).isEqualTo(1);
        JsonNode record = page.path("records").get(0);
        assertThat(record.path("documentId").asLong()).isEqualTo(publishedDocId);
        assertThat(record.path("docName").asText()).isEqualTo("开放接口测试文档一");
        assertThat(record.path("categoryCode").asText()).isEqualTo(CHILD_CATEGORY_CODE);
        assertThat(record.path("categoryName").asText()).isEqualTo("开放接口测试子分类");
        assertThat(record.path("deptName").asText()).isEqualTo("开放接口测试部门");
        assertThat(record.path("ownerName").asText()).isEqualTo("开放接口测试超管");

        JsonNode version = record.path("currentVersion");
        assertThat(version.path("versionNo").asText()).isEqualTo("1.0");
        assertThat(version.path("fileName").asText()).isEqualTo("twd-open-一.txt");
        assertThat(version.path("fileExt").asText()).isEqualTo("txt");
        assertThat(version.path("previewable").asBoolean()).isTrue();
        assertThat(version.path("previewUrl").asText()).contains("/");
        assertThat(version.path("urlExpiresAt").asText()).isNotBlank();
        // 链接指向本地 MinIO，取回来的内容与上传的一致
        // （用 URI.create 而不是字符串 URL：预签名参数已编码，交给模板再编码一次会破坏签名）
        String downloadUrl = version.path("downloadUrl").asText();
        ResponseEntity<byte[]> downloaded = restTemplate.exchange(URI.create(downloadUrl), HttpMethod.GET, null,
                byte[].class);
        assertThat(downloaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(downloaded.getBody()).isEqualTo(TXT_CONTENT.getBytes(StandardCharsets.UTF_8));

        // 扩展字段：两个字段都在，带编码、名称与值
        JsonNode extFields = record.path("extFields");
        assertThat(extFields.size()).isEqualTo(2);
        Map<String, String> extByCode = new HashMap<>();
        extFields.forEach(field -> extByCode.put(field.path("fieldCode").asText(), field.path("value").asText()));
        assertThat(extByCode).containsEntry(PARENT_FIELD_CODE, "甲部").containsEntry(CHILD_FIELD_CODE, "下料");
    }

    @Test
    @DisplayName("不可在线预览的格式：返回下载链接但不给预览链接")
    void nonPreviewableFormatHasNoPreviewUrl() throws Exception {
        JsonNode page = post("/open/api/documents/query", Map.of("pageNum", 1, "pageSize", 10,
                "docNo", DOC_ZIP_NO), null, HttpStatus.OK).path("data");
        assertThat(page.path("total").asLong()).isEqualTo(1);
        JsonNode version = page.path("records").get(0).path("currentVersion");
        assertThat(version.path("fileExt").asText()).isEqualTo("zip");
        assertThat(version.path("previewable").asBoolean()).isFalse();
        assertThat(version.path("previewUrl").isNull()).isTrue();
        assertThat(version.path("downloadUrl").asText()).isNotBlank();
    }

    /* ------------------------------ 组合筛选与分页 ------------------------------ */

    @Test
    @DisplayName("组合筛选：分类编码精确、编号与名称模糊，条件之间是且")
    void combinedFilters() throws Exception {
        JsonNode byCategory = get("/open/api/documents?pageNum=1&pageSize=100&categoryCode=" + CHILD_CATEGORY_CODE,
                null, HttpStatus.OK).path("data");
        assertThat(byCategory.path("total").asLong()).isGreaterThanOrEqualTo(1);
        byCategory.path("records").forEach(record ->
                assertThat(record.path("categoryCode").asText()).isEqualTo(CHILD_CATEGORY_CODE));

        JsonNode byParentCategory = get("/open/api/documents?pageNum=1&pageSize=100&categoryCode=" + CATEGORY_CODE,
                null, HttpStatus.OK).path("data");
        // 分类编码是精确匹配：父分类不包含子分类的文档
        byParentCategory.path("records").forEach(record ->
                assertThat(record.path("categoryCode").asText()).isEqualTo(CATEGORY_CODE));
        assertThat(byParentCategory.path("total").asLong()).isGreaterThanOrEqualTo(1);

        JsonNode byNo = get("/open/api/documents?pageNum=1&pageSize=100&docNo=" + DOC_PUBLISHED_NO,
                null, HttpStatus.OK).path("data");
        assertThat(byNo.path("total").asLong()).isEqualTo(1);

        JsonNode byName = get("/open/api/documents?pageNum=1&pageSize=100&docName=开放接口测试文档一",
                null, HttpStatus.OK).path("data");
        assertThat(byName.path("total").asLong()).isEqualTo(1);

        // 编号与名称同时给、互不匹配时返回空（条件之间是"与"）
        JsonNode conflict = get("/open/api/documents?pageNum=1&pageSize=100&docNo=" + DOC_PUBLISHED_NO
                + "&docName=不存在的名称", null, HttpStatus.OK).path("data");
        assertThat(conflict.path("total").asLong()).isZero();
    }

    @Test
    @DisplayName("自定义字段组合筛选：多组之间是且，未知编码与空值都明确拒绝")
    void extFieldFilters() throws Exception {
        JsonNode both = post("/open/api/documents/query", Map.of("pageNum", 1, "pageSize", 100,
                "extFilters", List.of(
                        Map.of("fieldCode", PARENT_FIELD_CODE, "value", "甲"),
                        Map.of("fieldCode", CHILD_FIELD_CODE, "value", "下料"))),
                null, HttpStatus.OK).path("data");
        assertThat(both.path("total").asLong()).isEqualTo(1);
        assertThat(both.path("records").get(0).path("docNo").asText()).isEqualTo(DOC_PUBLISHED_NO);

        JsonNode mismatch = post("/open/api/documents/query", Map.of("pageNum", 1, "pageSize", 100,
                "extFilters", List.of(
                        Map.of("fieldCode", PARENT_FIELD_CODE, "value", "甲"),
                        Map.of("fieldCode", CHILD_FIELD_CODE, "value", "焊接"))),
                null, HttpStatus.OK).path("data");
        assertThat(mismatch.path("total").asLong()).isZero();

        JsonNode unknown = post("/open/api/documents/query", Map.of("pageNum", 1, "pageSize", 100,
                "extFilters", List.of(Map.of("fieldCode", "notExistsField", "value", "x"))),
                null, HttpStatus.BAD_REQUEST);
        assertThat(unknown.path("message").asText()).contains("自定义字段编码不存在");

        JsonNode blankValue = post("/open/api/documents/query", Map.of("pageNum", 1, "pageSize", 100,
                "extFilters", List.of(Map.of("fieldCode", PARENT_FIELD_CODE, "value", " "))),
                null, HttpStatus.BAD_REQUEST);
        assertThat(blankValue.path("message").asText()).contains("自定义字段条件缺少值");
    }

    @Test
    @DisplayName("分页：每页默认 100，硬上限 200，越界与非法页码直接 400")
    void paginationLimits() throws Exception {
        JsonNode defaultPage = get("/open/api/documents", null, HttpStatus.OK).path("data");
        assertThat(defaultPage.path("pageSize").asLong()).isEqualTo(100);
        assertThat(defaultPage.path("pageNum").asLong()).isEqualTo(1);

        get("/open/api/documents?pageNum=1&pageSize=200", null, HttpStatus.OK);
        JsonNode overLimit = get("/open/api/documents?pageNum=1&pageSize=201", null, HttpStatus.BAD_REQUEST);
        assertThat(overLimit.path("message").asText()).contains("每页条数不能超过 200");
        JsonNode badPageNum = get("/open/api/documents?pageNum=0&pageSize=10", null, HttpStatus.BAD_REQUEST);
        assertThat(badPageNum.path("message").asText()).contains("页码不能小于 1");
    }

    /* ------------------------------ 调用约束 ------------------------------ */

    @Test
    @DisplayName("开放接口不写访问日志：调用方没有身份，日志里不留假的操作人")
    void openApiDoesNotWriteAccessLog() throws Exception {
        Integer before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_access_log "
                + "WHERE document_id = ?", Integer.class, publishedDocId);
        get("/open/api/documents?pageNum=1&pageSize=100&docNo=" + DOC_PUBLISHED_NO, null, HttpStatus.OK);
        post("/open/api/documents/query", Map.of("pageNum", 1, "pageSize", 10, "docNo", DOC_PUBLISHED_NO),
                null, HttpStatus.OK);
        Integer after = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_access_log "
                + "WHERE document_id = ?", Integer.class, publishedDocId);
        assertThat(after).isEqualTo(before);
    }

    /* ------------------------------ 测试工具 ------------------------------ */

    private void insertField(long id, long categoryId, String fieldCode, String fieldName,
                             int fieldType, int isSearchable, int status, String optionsJson) {
        jdbcTemplate.update("INSERT INTO doc_category_field (id, category_id, field_code, field_name, field_type, "
                        + "is_required, is_searchable, sort_no, options_json, status) "
                        + "VALUES (?, ?, ?, ?, ?, 0, ?, 1, ?, ?)",
                id, categoryId, fieldCode, fieldName, fieldType, isSearchable, optionsJson, status);
    }

    private JsonNode findCategory(JsonNode nodes, String categoryCode) {
        for (JsonNode node : nodes) {
            if (categoryCode.equals(node.path("categoryCode").asText())) {
                return node;
            }
            JsonNode found = findCategory(node.path("children"), categoryCode);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private List<String> fieldCodes(JsonNode fields) {
        List<String> codes = new java.util.ArrayList<>();
        fields.forEach(field -> codes.add(field.path("fieldCode").asText()));
        return codes;
    }

    private long createDocumentViaApi(String docNo, String docName, long categoryId) {
        JsonNode response = post("/api/doc/documents", Map.of(
                "docNo", docNo,
                "docName", docName,
                "categoryId", categoryId,
                "deptId", DEPT_ID,
                "ownerUserId", ADMIN_ID,
                "accessPolicy", 2), adminToken, HttpStatus.OK);
        return response.path("data").asLong();
    }

    private long uploadFile(String fileName, byte[] content, String contentType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(adminToken);
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new org.springframework.core.io.ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        });
        ResponseEntity<String> response = restTemplate.exchange("/api/files/upload", HttpMethod.POST,
                new HttpEntity<>(body, headers), String.class);
        assertThat(response.getStatusCode()).as("上传响应：%s", response.getBody()).isEqualTo(HttpStatus.OK);
        return readTree(response.getBody()).path("data").path("id").asLong();
    }

    /** 上传版本：版本号留给规则生成（默认规则不允许手工输入），够用即可 */
    private long uploadVersion(long documentId, long fileId) {
        JsonNode response = post("/api/doc/documents/" + documentId + "/versions",
                Map.of("fileId", fileId, "changeSummary", "开放接口测试版本"), adminToken, HttpStatus.OK);
        return response.path("data").asLong();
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
        String testDocIds = "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-OPEN-%')";
        jdbcTemplate.update("DELETE FROM doc_document_ext WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_change_log WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_access_log WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM sys_oper_log WHERE biz_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_version WHERE document_id IN " + testDocIds);
        jdbcTemplate.update("DELETE FROM doc_document WHERE doc_no LIKE 'TWD-OPEN-%'");
        jdbcTemplate.update("DELETE FROM doc_file_object WHERE original_file_name LIKE 'twd-open-%'");
        jdbcTemplate.update("DELETE FROM doc_category_field WHERE field_code LIKE 'twdOpen%'");
        jdbcTemplate.update("DELETE FROM doc_category WHERE category_code LIKE 'TWD_OPEN_%'");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id = ?", ADMIN_ID);
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id = ?", DEPT_ID);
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
