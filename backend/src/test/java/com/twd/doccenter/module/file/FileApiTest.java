package com.twd.doccenter.module.file;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.config.properties.MinioProperties;
import io.minio.MinioClient;
import io.minio.RemoveObjectArgs;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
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
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模块九（文件服务）的本地环境接口测试：跑真实的 HTTP + MySQL + Redis + MinIO 链路，
 * 覆盖通用上传、文件查询、预览与下载链接，以及上传校验、权限拦截、访问日志留痕。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380 / MinIO 9000），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9801 起的固定主键、账号统一带 {@code twd_file_} 前缀，只增删自己造的行，
 * 不触碰初始化数据里的 admin / zhangsan；上传产生的对象与文件记录在用例结束时一并清掉。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class FileApiTest {

    /** 明文 123456 的 BCrypt 密文 */
    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    /** 测试用操作人：系统超管，跳过权限标识校验 */
    private static final long OPERATOR_ID = 9801L;
    private static final String OPERATOR = "twd_file_operator";
    /** 测试用受限账号：只授了文档查看，用来验证上传 / 预览 / 下载被 403 拦下 */
    private static final long VIEWER_ID = 9802L;
    private static final String VIEWER = "twd_file_viewer";

    /**
     * 测试用账号：文档查看 + 预览 + 下载三个标识都授了，
     * 用来验证"标识齐全但看不见该文档"时文件接口仍然拦下（文档级权限）。
     */
    private static final long FILE_PERM_ROLE_ID = 9802L;
    private static final long FILE_PERM_USER_ID = 9803L;
    private static final String FILE_PERM_USER = "twd_file_perm";

    private static final long ROLE_ID = 9801L;
    /** 初始化数据里的「文档台账」菜单（权限标识 doc:document:view），授权给只读账号 */
    private static final long VIEW_MENU_ID = 204L;
    /** 「下载文件」菜单（doc:document:download）与「在线预览」菜单（doc:document:preview） */
    private static final long DOWNLOAD_MENU_ID = 2050L;
    private static final long PREVIEW_MENU_ID = 2051L;

    private static final long CATEGORY_ID = 9801L;
    private static final String CATEGORY_CODE = "TWD_FILE_CATEGORY";
    private static final long PLAIN_DOC_ID = 9801L;
    private static final long PLAIN_VERSION_ID = 9801L;
    private static final long CONTROLLED_DOC_ID = 9802L;
    private static final long CONTROLLED_VERSION_ID = 9802L;

    /** 初始化脚本里的上传大小配置行 */
    private static final long CONFIG_MAX_SIZE_ID = 1L;
    /** 初始化脚本里的后缀白名单配置行 */
    private static final long CONFIG_ALLOWED_EXT_ID = 2L;

    /** 对象键里的 UUID（去掉短横线后的 32 位十六进制） */
    private static final String UUID_REGEX = ".*[0-9a-f]{32}\\..*";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private MinioProperties minioProperties;

    private String operatorToken;
    private String viewerToken;
    private String filePermToken;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();
        // 初始化数据是测试的前置：配置被上个用例改过时恢复原值
        restoreConfigs();

        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '文件测试角色', 'TWD_FILE_ROLE', 4, 1)", ROLE_ID);
        // 复用初始化数据里的「文档台账」菜单：权限标识在 sys_menu 上全局唯一
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)", ROLE_ID, VIEW_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '文件测试操作人', 2, 1, 1)", OPERATOR_ID, OPERATOR, PASSWORD_HASH);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '文件测试只读账号', 2, 1, 0)", VIEWER_ID, VIEWER, PASSWORD_HASH);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", VIEWER_ID, ROLE_ID);

        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '文件测试角色2', 'TWD_FILE_ROLE_2', 4, 1)", FILE_PERM_ROLE_ID);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)", FILE_PERM_ROLE_ID, VIEW_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                FILE_PERM_ROLE_ID, PREVIEW_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)",
                FILE_PERM_ROLE_ID, DOWNLOAD_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '文件测试标识账号', 2, 1, 0)", FILE_PERM_USER_ID, FILE_PERM_USER, PASSWORD_HASH);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)",
                FILE_PERM_USER_ID, FILE_PERM_ROLE_ID);

        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, status, sort_no) "
                + "VALUES (?, 0, '文件测试分类', ?, 1, 1)", CATEGORY_ID, CATEGORY_CODE);
        jdbcTemplate.update("INSERT INTO doc_document (id, doc_no, doc_name, category_id, dept_id, owner_user_id, "
                + "access_policy, confidentiality_level, control_level, status, version) "
                + "VALUES (?, 'TWD-FILE-TEST-001', '文件服务测试文档', ?, 2, ?, 2, 1, 1, 3, 0)",
                PLAIN_DOC_ID, CATEGORY_ID, OPERATOR_ID);
        jdbcTemplate.update("INSERT INTO doc_document (id, doc_no, doc_name, category_id, dept_id, owner_user_id, "
                + "access_policy, confidentiality_level, control_level, status, version) "
                + "VALUES (?, 'TWD-FILE-TEST-002', '受控文档（预览件下载）', ?, 2, ?, 2, 3, 2, 3, 0)",
                CONTROLLED_DOC_ID, CATEGORY_ID, OPERATOR_ID);
        jdbcTemplate.update("INSERT INTO doc_version (id, document_id, version_no, version_seq, version_type, "
                + "file_upload_status, status, is_current) VALUES (?, ?, 'A', 1, 1, 2, 3, 1)",
                PLAIN_VERSION_ID, PLAIN_DOC_ID);
        jdbcTemplate.update("INSERT INTO doc_version (id, document_id, version_no, version_seq, version_type, "
                + "file_upload_status, status, is_current) VALUES (?, ?, 'A', 1, 1, 2, 3, 1)",
                CONTROLLED_VERSION_ID, CONTROLLED_DOC_ID);

        operatorToken = login(OPERATOR, PASSWORD);
        viewerToken = login(VIEWER, PASSWORD);
        filePermToken = login(FILE_PERM_USER, PASSWORD);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
        restoreConfigs();
    }

    private void cleanUp() {
        deleteUploadedObjects();
        jdbcTemplate.update("DELETE FROM doc_permission_rule WHERE target_id IN (?, ?)", PLAIN_DOC_ID, CONTROLLED_DOC_ID);
        jdbcTemplate.update("DELETE FROM doc_access_log WHERE document_id IN (?, ?)", PLAIN_DOC_ID, CONTROLLED_DOC_ID);
        jdbcTemplate.update("DELETE FROM doc_version WHERE id IN (?, ?)", PLAIN_VERSION_ID, CONTROLLED_VERSION_ID);
        jdbcTemplate.update("DELETE FROM doc_document WHERE id IN (?, ?)", PLAIN_DOC_ID, CONTROLLED_DOC_ID);
        jdbcTemplate.update("DELETE FROM doc_category WHERE id = ?", CATEGORY_ID);
        jdbcTemplate.update("DELETE FROM sys_role_menu WHERE role_id IN (?, ?)", ROLE_ID, FILE_PERM_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (?, ?, ?)",
                OPERATOR_ID, VIEWER_ID, FILE_PERM_USER_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?, ?)",
                OPERATOR_ID, VIEWER_ID, FILE_PERM_USER_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id IN (?, ?)", ROLE_ID, FILE_PERM_ROLE_ID);
        // 操作日志与访问日志按"只增不删"的规则保留，不清理
    }

    /** 上传产生的文件记录与对象存储里的对象都要清掉，避免本地桶越跑越大 */
    private void deleteUploadedObjects() {
        List<String> objectKeys = jdbcTemplate.queryForList(
                "SELECT object_key FROM doc_file_object WHERE created_by IN (?, ?, ?)", String.class,
                OPERATOR_ID, VIEWER_ID, FILE_PERM_USER_ID);
        for (String objectKey : objectKeys) {
            try {
                minioClient.removeObject(RemoveObjectArgs.builder()
                        .bucket(minioProperties.getBucket())
                        .object(objectKey)
                        .build());
            } catch (Exception ignored) {
                // 对象不存在或 MinIO 未起：清理失败不影响用例结论
            }
        }
        jdbcTemplate.update("DELETE FROM doc_file_object WHERE created_by IN (?, ?, ?)",
                OPERATOR_ID, VIEWER_ID, FILE_PERM_USER_ID);
    }

    private void restoreConfigs() {
        jdbcTemplate.update("UPDATE sys_config SET config_value = '200', status = 1 WHERE id = ?", CONFIG_MAX_SIZE_ID);
        jdbcTemplate.update("UPDATE sys_config SET config_value = "
                + "'pdf,doc,docx,xls,xlsx,ppt,pptx,dwg,dxf,jpg,jpeg,png,txt,zip,rar,7z', status = 1 WHERE id = ?",
                CONFIG_ALLOWED_EXT_ID);
    }

    /* ------------------------------- 通用上传 ------------------------------- */

    @Test
    @DisplayName("通用上传：落库字段完整，对象可下载且内容与上传一致，操作日志留痕")
    void uploadStoresFileAndWritesOperLog() throws Exception {
        byte[] content = "TWD-FILE-API-TEST-PDF-CONTENT".getBytes(StandardCharsets.UTF_8);
        JsonNode uploaded = upload("文件服务测试.pdf", content, "application/pdf", operatorToken, HttpStatus.OK)
                .path("data");

        long fileId = uploaded.path("id").asLong();
        assertThat(fileId).isPositive();
        assertThat(uploaded.path("originalFileName").asText()).isEqualTo("文件服务测试.pdf");
        assertThat(uploaded.path("fileExt").asText()).isEqualTo("pdf");
        assertThat(uploaded.path("fileSize").asLong()).isEqualTo(content.length);
        assertThat(uploaded.path("contentType").asText()).isEqualTo("application/pdf");
        assertThat(uploaded.path("fileMd5").asText()).isEqualTo(digestHex("MD5", content));
        assertThat(uploaded.path("fileSha256").asText()).isEqualTo(digestHex("SHA-256", content));
        assertThat(uploaded.path("previewable").asBoolean()).isTrue();
        assertThat(uploaded.path("createdAt").asText()).isNotBlank();

        // 落库：对象键含 UUID（同名文件反复上传不会互相覆盖），存储文件名即对象键的文件名
        String objectKey = jdbcTemplate.queryForObject(
                "SELECT object_key FROM doc_file_object WHERE id = ?", String.class, fileId);
        String storedFileName = jdbcTemplate.queryForObject(
                "SELECT stored_file_name FROM doc_file_object WHERE id = ?", String.class, fileId);
        assertThat(objectKey).matches("doc/\\d{6}/[0-9a-f]{32}\\.pdf");
        assertThat(objectKey).endsWith(storedFileName);
        Integer uploadStatus = jdbcTemplate.queryForObject(
                "SELECT upload_status FROM doc_file_object WHERE id = ?", Integer.class, fileId);
        assertThat(uploadStatus).isEqualTo(1);

        // 下载链接能真的取到对象，且内容一致（签名参数覆盖了响应头，浏览器按原始文件名存盘）
        JsonNode download = get("/api/files/" + fileId + "/download-url", operatorToken, HttpStatus.OK).path("data");
        ResponseEntity<byte[]> downloaded = fetchPresigned(download.path("url").asText());
        assertThat(downloaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(downloaded.getBody()).isEqualTo(content);
        assertThat(downloaded.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment");

        // 操作日志：模块 FILE、业务类型 FILE_UPLOAD、结果成功、业务ID 指向文件
        Integer operLogCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_oper_log "
                + "WHERE module_name = 'FILE' AND biz_type = 'FILE_UPLOAD' AND biz_id = ? "
                + "AND operation_result = 1", Integer.class, fileId);
        assertThat(operLogCount).isEqualTo(1);

        // 还没关联到文档版本的文件不写访问日志
        Integer accessLogCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM doc_access_log WHERE document_id IN (?, ?)", Integer.class,
                PLAIN_DOC_ID, CONTROLLED_DOC_ID);
        assertThat(accessLogCount).isZero();
    }

    @Test
    @DisplayName("上传校验：空文件、无扩展名、白名单外的类型、超过大小上限都被拒绝")
    void uploadRejectsInvalidFile() throws Exception {
        byte[] content = "content".getBytes(StandardCharsets.UTF_8);

        JsonNode empty = upload("空文件.pdf", new byte[0], "application/pdf", operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(empty.path("message").asText()).contains("上传的文件为空");

        JsonNode noExt = upload("没有扩展名", content, "application/octet-stream", operatorToken,
                HttpStatus.BAD_REQUEST);
        assertThat(noExt.path("message").asText()).contains("无法识别文件类型");

        JsonNode notAllowed = upload("木马.exe", content, "application/octet-stream", operatorToken,
                HttpStatus.BAD_REQUEST);
        assertThat(notAllowed.path("message").asText()).contains("不支持的文件类型");

        // 大小上限读 sys_config：把上限压到 1MB 后传 1.5MB
        jdbcTemplate.update("UPDATE sys_config SET config_value = '1' WHERE id = ?", CONFIG_MAX_SIZE_ID);
        byte[] big = new byte[1024 * 1024 + 512 * 1024];
        JsonNode tooLarge = upload("大文件.pdf", big, "application/pdf", operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(tooLarge.path("message").asText()).contains("文件大小不能超过 1 MB");

        // 上传失败不留文件记录，只留失败日志
        Integer fileCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM doc_file_object WHERE created_by = ?", Integer.class, OPERATOR_ID);
        assertThat(fileCount).isZero();
        Integer failureLogCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_oper_log "
                + "WHERE module_name = 'FILE' AND biz_type = 'FILE_UPLOAD' AND operation_result = 0 "
                + "AND operator_user_id = ?", Integer.class, OPERATOR_ID);
        assertThat(failureLogCount).isGreaterThanOrEqualTo(4);
    }

    @Test
    @DisplayName("上传校验：后缀白名单未配置时拒绝上传，而不是放开限制")
    void uploadRequiresConfiguredExtWhitelist() throws Exception {
        jdbcTemplate.update("UPDATE sys_config SET status = 0 WHERE id = ?", CONFIG_ALLOWED_EXT_ID);

        JsonNode blocked = upload("白名单未配置.pdf", "content".getBytes(StandardCharsets.UTF_8),
                "application/pdf", operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(blocked.path("message").asText()).contains("未配置允许上传的文件类型");

        JsonNode policy = get("/api/files/upload-policy", operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(policy.path("message").asText()).contains("未配置允许上传的文件类型");

        jdbcTemplate.update("UPDATE sys_config SET status = 1 WHERE id = ?", CONFIG_ALLOWED_EXT_ID);
        JsonNode policyAfterFix = get("/api/files/upload-policy", operatorToken, HttpStatus.OK).path("data");
        assertThat(policyAfterFix.path("maxUploadSizeMb").asLong()).isEqualTo(200);
        assertThat(policyAfterFix.path("allowedFileExt").isArray()).isTrue();
    }

    /* ------------------------------- 权限校验 ------------------------------- */

    @Test
    @DisplayName("权限：只有文档查看权限的账号能查文件，上传 / 预览 / 下载一律 403")
    void fileOperationsRequirePermission() throws Exception {
        byte[] content = "TWD-PERMISSION-TEST".getBytes(StandardCharsets.UTF_8);
        long fileId = upload("权限测试.pdf", content, "application/pdf", operatorToken, HttpStatus.OK)
                .path("data").path("id").asLong();

        JsonNode forbiddenUpload = upload("越权上传.pdf", content, "application/pdf", viewerToken,
                HttpStatus.FORBIDDEN);
        assertThat(forbiddenUpload.path("code").asInt()).isEqualTo(403);

        get("/api/files/" + fileId + "/preview-url", viewerToken, HttpStatus.FORBIDDEN);
        get("/api/files/" + fileId + "/download-url", viewerToken, HttpStatus.FORBIDDEN);
        get("/api/files/upload-policy", viewerToken, HttpStatus.FORBIDDEN);

        // 文件还没关联到版本时也没有文档可判，这时只允许上传人自己取（超管放行）：
        // 该账号有 doc:document:view，但这不是他上传的，所以查详情同样 403
        get("/api/files/" + fileId, viewerToken, HttpStatus.FORBIDDEN);
        JsonNode detail = get("/api/files/" + fileId, operatorToken, HttpStatus.OK).path("data");
        assertThat(detail.path("id").asLong()).isEqualTo(fileId);
    }

    @Test
    @DisplayName("文档级权限：标识齐全但看不见该文档时，文件接口一律 403；补上文档级规则后放行")
    void fileUrlsHonorDocumentPermission() throws Exception {
        byte[] content = "TWD-DOC-PERMISSION".getBytes(StandardCharsets.UTF_8);
        long fileId = upload("文档级权限.pdf", content, "application/pdf", operatorToken, HttpStatus.OK)
                .path("data").path("id").asLong();
        // 挂到测试文档上：访问策略=继承分类且没有任何权限规则，非超管按"失败关闭"看不见
        jdbcTemplate.update("UPDATE doc_version SET file_id = ? WHERE id = ?", fileId, PLAIN_VERSION_ID);

        // 预览、下载、文件详情、按文档查、按版本查：五个入口都要过文档级判定
        assertThat(get("/api/files/" + fileId + "/preview-url", filePermToken, HttpStatus.FORBIDDEN)
                .path("code").asInt()).isEqualTo(403);
        assertThat(get("/api/files/" + fileId + "/download-url", filePermToken, HttpStatus.FORBIDDEN)
                .path("code").asInt()).isEqualTo(403);
        get("/api/files/" + fileId, filePermToken, HttpStatus.FORBIDDEN);
        get("/api/files?documentId=" + PLAIN_DOC_ID, filePermToken, HttpStatus.FORBIDDEN);
        get("/api/files?versionId=" + PLAIN_VERSION_ID, filePermToken, HttpStatus.FORBIDDEN);

        // 被拦下的请求不能留下"成功访问"的记录：失败不写访问日志（写日志在权限判定之后）
        Integer accessLogCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM doc_access_log WHERE document_id = ?", Integer.class, PLAIN_DOC_ID);
        assertThat(accessLogCount).isZero();

        // 超管不受数据范围与规则限制，照旧能取
        get("/api/files/" + fileId + "/preview-url", operatorToken, HttpStatus.OK);

        // 给该角色补一条文档级规则（可查看 + 可下载）：同一个人立刻能取到
        jdbcTemplate.update("INSERT INTO doc_permission_rule "
                + "(target_type, target_id, subject_type, subject_id, can_view, can_download) "
                + "VALUES (2, ?, 1, ?, 1, 1)", PLAIN_DOC_ID, FILE_PERM_ROLE_ID);

        JsonNode preview = get("/api/files/" + fileId + "/preview-url", filePermToken, HttpStatus.OK).path("data");
        assertThat(preview.path("url").asText()).startsWith("http");
        get("/api/files/" + fileId + "/download-url", filePermToken, HttpStatus.OK);
        assertThat(get("/api/files?documentId=" + PLAIN_DOC_ID, filePermToken, HttpStatus.OK)
                .path("data")).hasSize(1);

        // 放行后访问日志成对留痕：超管预览 + 该账号预览 + 该账号下载
        Integer logged = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM doc_access_log WHERE document_id = ? AND result_status = 1",
                Integer.class, PLAIN_DOC_ID);
        assertThat(logged).isEqualTo(3);
    }

    /* ------------------------------- 文件查询 ------------------------------- */

    @Test
    @DisplayName("文件查询：按文件编号、按版本、按文档都能查到，带出版本与受控信息")
    void queryFilesByVersionAndDocument() throws Exception {
        long mainFileId = upload("原件.pdf", "MAIN".getBytes(StandardCharsets.UTF_8), "application/pdf",
                operatorToken, HttpStatus.OK).path("data").path("id").asLong();
        long previewFileId = upload("受控件.pdf", "PREVIEW".getBytes(StandardCharsets.UTF_8), "application/pdf",
                operatorToken, HttpStatus.OK).path("data").path("id").asLong();
        jdbcTemplate.update("UPDATE doc_version SET file_id = ? WHERE id = ?", mainFileId, PLAIN_VERSION_ID);
        jdbcTemplate.update("UPDATE doc_version SET file_id = ?, preview_file_id = ? WHERE id = ?",
                mainFileId, previewFileId, CONTROLLED_VERSION_ID);

        JsonNode byFileId = get("/api/files/" + mainFileId, operatorToken, HttpStatus.OK).path("data");
        assertThat(byFileId.path("originalFileName").asText()).isEqualTo("原件.pdf");

        JsonNode byVersion = get("/api/files?versionId=" + CONTROLLED_VERSION_ID, operatorToken, HttpStatus.OK)
                .path("data");
        assertThat(byVersion).hasSize(2);
        assertThat(byVersion.get(0).path("fileRole").asText()).isEqualTo("MAIN");
        assertThat(byVersion.get(1).path("fileRole").asText()).isEqualTo("PREVIEW");
        assertThat(byVersion.get(0).path("documentId").asLong()).isEqualTo(CONTROLLED_DOC_ID);
        assertThat(byVersion.get(0).path("docNo").asText()).isEqualTo("TWD-FILE-TEST-002");
        assertThat(byVersion.get(0).path("controlLevel").asInt()).isEqualTo(2);
        assertThat(byVersion.get(0).path("versionNo").asText()).isEqualTo("A");
        assertThat(byVersion.get(0).path("currentVersion").asBoolean()).isTrue();
        assertThat(byVersion.get(0).path("previewable").asBoolean()).isTrue();

        JsonNode byDocument = get("/api/files?documentId=" + PLAIN_DOC_ID, operatorToken, HttpStatus.OK).path("data");
        assertThat(byDocument).hasSize(1);
        assertThat(byDocument.get(0).path("fileId").asLong()).isEqualTo(mainFileId);

        // 两个条件都给时按交集：该版本不属于这个文档，结果为空
        JsonNode intersect = get("/api/files?documentId=" + PLAIN_DOC_ID + "&versionId=" + CONTROLLED_VERSION_ID,
                operatorToken, HttpStatus.OK).path("data");
        assertThat(intersect).isEmpty();

        // 一个条件都不给：报参数错误，避免把整库版本文件捞出来
        JsonNode missingCondition = get("/api/files", operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(missingCondition.path("message").asText()).contains("请指定文档或版本");

        JsonNode notFound = get("/api/files/99999999", operatorToken, HttpStatus.NOT_FOUND);
        assertThat(notFound.path("message").asText()).isEqualTo("文件不存在");
    }

    @Test
    @DisplayName("预览链接：文本类文件声明 UTF-8 字符集，中文内容不会变乱码")
    void previewUrlDeclaresUtf8ForTextFiles() throws Exception {
        byte[] content = "文件服务在线预览验证\n第二行中文内容\n".getBytes(StandardCharsets.UTF_8);
        long fileId = upload("中文说明.txt", content, "text/plain", operatorToken, HttpStatus.OK)
                .path("data").path("id").asLong();

        JsonNode preview = get("/api/files/" + fileId + "/preview-url", operatorToken, HttpStatus.OK).path("data");
        ResponseEntity<byte[]> response = fetchPresigned(preview.path("url").asText());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE)).contains("charset=UTF-8");
        assertThat(new String(response.getBody(), StandardCharsets.UTF_8)).isEqualTo(new String(content,
                StandardCharsets.UTF_8));
    }

    /* --------------------------- 预览与下载链接 ---------------------------- */

    @Test
    @DisplayName("预览链接：可预览格式返回可访问的短链并记访问日志，不可预览格式明确拒绝")
    void previewUrlSupportsPreviewableFormatsOnly() throws Exception {
        byte[] content = "TWD-PREVIEW-CONTENT".getBytes(StandardCharsets.UTF_8);
        long pdfFileId = upload("预览件.pdf", content, "application/pdf", operatorToken, HttpStatus.OK)
                .path("data").path("id").asLong();
        long cadFileId = upload("图纸.dwg", content, "application/acad", operatorToken, HttpStatus.OK)
                .path("data").path("id").asLong();
        jdbcTemplate.update("UPDATE doc_version SET file_id = ? WHERE id = ?", pdfFileId, PLAIN_VERSION_ID);
        jdbcTemplate.update("UPDATE doc_version SET file_id = ? WHERE id = ?", cadFileId, CONTROLLED_VERSION_ID);

        JsonNode preview = get("/api/files/" + pdfFileId + "/preview-url", operatorToken, HttpStatus.OK)
                .path("data");
        assertThat(preview.path("previewable").asBoolean()).isTrue();
        assertThat(preview.path("expiresAt").asText()).isNotBlank();
        String url = preview.path("url").asText();
        assertThat(url).contains("X-Amz-Signature");

        // 预签名链接是内联预览：响应头是 inline，内容与上传一致
        ResponseEntity<byte[]> inline = fetchPresigned(url);
        assertThat(inline.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inline.getBody()).isEqualTo(content);
        assertThat(inline.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("inline");

        // 访问日志：access_type = 2 在线预览，记录文档与版本
        Integer previewLogs = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_access_log "
                + "WHERE document_id = ? AND version_id = ? AND access_type = 2 AND result_status = 1 "
                + "AND operator_user_id = ?", Integer.class, PLAIN_DOC_ID, PLAIN_VERSION_ID, OPERATOR_ID);
        assertThat(previewLogs).isEqualTo(1);

        JsonNode unsupported = get("/api/files/" + cadFileId + "/preview-url", operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(unsupported.path("message").asText()).contains("不支持在线预览");
    }

    @Test
    @DisplayName("下载链接：原件记「下载原件」、受控件记「下载受控件」，文件名按原始名返回")
    void downloadUrlLogsAccessTypeByFileRole() throws Exception {
        long mainFileId = upload("原件 带空格.pdf", "MAIN".getBytes(StandardCharsets.UTF_8), "application/pdf",
                operatorToken, HttpStatus.OK).path("data").path("id").asLong();
        long previewFileId = upload("受控件副本.pdf", "PREVIEW".getBytes(StandardCharsets.UTF_8), "application/pdf",
                operatorToken, HttpStatus.OK).path("data").path("id").asLong();
        long controlledMainFileId = upload("受控件原件.pdf", "CONTROLLED-MAIN".getBytes(StandardCharsets.UTF_8),
                "application/pdf", operatorToken, HttpStatus.OK).path("data").path("id").asLong();
        jdbcTemplate.update("UPDATE doc_version SET file_id = ? WHERE id = ?", mainFileId, PLAIN_VERSION_ID);
        jdbcTemplate.update("UPDATE doc_version SET file_id = ?, preview_file_id = ? WHERE id = ?",
                controlledMainFileId, previewFileId, CONTROLLED_VERSION_ID);

        // 原始文件：access_type = 3 下载原件
        JsonNode mainDownload = get("/api/files/" + mainFileId + "/download-url", operatorToken, HttpStatus.OK)
                .path("data");
        Integer originalLogs = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_access_log "
                + "WHERE document_id = ? AND version_id = ? AND access_type = 3", Integer.class,
                PLAIN_DOC_ID, PLAIN_VERSION_ID);
        assertThat(originalLogs).isEqualTo(1);

        // 预览件（受控件）：access_type = 4 下载受控件
        get("/api/files/" + previewFileId + "/download-url", operatorToken, HttpStatus.OK);
        Integer controlledLogs = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_access_log "
                + "WHERE document_id = ? AND version_id = ? AND access_type = 4", Integer.class,
                CONTROLLED_DOC_ID, CONTROLLED_VERSION_ID);
        assertThat(controlledLogs).isEqualTo(1);

        // 同一份原件在受控文档里仍按"下载原件"记，不会因为文档受控就改变文件角色判定
        get("/api/files/" + controlledMainFileId + "/download-url", operatorToken, HttpStatus.OK);
        Integer controlledOriginalLogs = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_access_log "
                + "WHERE document_id = ? AND version_id = ? AND access_type = 3", Integer.class,
                CONTROLLED_DOC_ID, CONTROLLED_VERSION_ID);
        assertThat(controlledOriginalLogs).isEqualTo(1);

        // 中文与空格的文件名按 RFC 5987 编码后写进 Content-Disposition，浏览器拿到的是原始名
        ResponseEntity<byte[]> response = fetchPresigned(mainDownload.path("url").asText());
        String disposition = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertThat(disposition).contains("filename*=UTF-8''");
        assertThat(disposition).contains("%E5%8E%9F%E4%BB%B6");
    }

    /* ------------------------------- 请求方法 ------------------------------- */

    private JsonNode upload(String fileName, byte[] content, String contentType, String token, HttpStatus expected) {
        HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.parseMediaType(contentType));
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new HttpEntity<>(new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        }, partHeaders));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(token);
        ResponseEntity<String> response = restTemplate.postForEntity("/api/files/upload",
                new HttpEntity<>(body, headers), String.class);
        assertThat(response.getStatusCode()).isEqualTo(expected);
        return readTree(response.getBody());
    }

    private String login(String username, String password) throws Exception {
        ResponseEntity<String> response = restTemplate.postForEntity("/api/auth/login",
                Map.of("username", username, "password", password), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return readTree(response.getBody()).path("data").path("token").asText();
    }

    private JsonNode get(String url, String token, HttpStatus expected) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        assertThat(response.getStatusCode()).isEqualTo(expected);
        return readTree(response.getBody());
    }

    /**
     * 直连对象存储的预签名地址。
     *
     * <p>必须用 {@link URI} 重载：{@code exchange(String, ...)} 会把已编码的 URL 当成模板再编码一次
     * （{@code %2F} 变成 {@code %252F}），MinIO 会以"X-Amz-Credential 格式不正确"返回 400。
     */
    private ResponseEntity<byte[]> fetchPresigned(String url) {
        return restTemplate.exchange(URI.create(url), HttpMethod.GET, null, byte[].class);
    }

    private JsonNode readTree(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            throw new IllegalStateException("响应体不是合法 JSON：" + body, ex);
        }
    }

    private String digestHex(String algorithm, byte[] content) throws Exception {
        byte[] digest = MessageDigest.getInstance(algorithm).digest(content);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            hex.append(String.format("%02x", value));
        }
        return hex.toString();
    }
}
