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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模块四（文档中心·分类与扩展字段）的本地环境接口测试：跑真实的 HTTP + MySQL + Redis 链路，
 * 覆盖分类树与增删改、扩展字段定义与继承、分类权限规则，以及权限拦截。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9701 起的固定主键、编码统一带 {@code TWD_} 前缀，只增删自己造的行，
 * 不触碰初始化数据里的分类与账号。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class CategoryApiTest {

    /** 明文 123456 的 BCrypt 密文 */
    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    /** 测试用操作人：系统超管，跳过权限标识校验 */
    private static final long OPERATOR_ID = 9701L;
    private static final String OPERATOR = "twd_doc_operator";
    /** 测试用受限账号：只授了分类查看，用来验证写接口被 403 拦下 */
    private static final long VIEWER_ID = 9702L;
    private static final String VIEWER = "twd_doc_viewer";

    private static final long ROLE_ID = 9701L;
    /** 初始化数据里的「分类管理」菜单（权限标识 doc:category:view），授权给测试用的只读角色 */
    private static final long CATEGORY_MENU_ID = 201L;

    /** 分类：根 / 子 / 另一个根（用于删除与编码冲突） */
    private static final long ROOT_CATEGORY_ID = 9701L;
    private static final long CHILD_CATEGORY_ID = 9702L;
    private static final long OTHER_CATEGORY_ID = 9703L;
    private static final String ROOT_CODE = "TWD_CAT_ROOT";
    private static final String CHILD_CODE = "TWD_CAT_CHILD";
    private static final String OTHER_CODE = "TWD_CAT_OTHER";

    /** 版本规则：一条启用、一条停用 */
    private static final long RULE_ID = 9701L;
    private static final long DISABLED_RULE_ID = 9702L;

    private static final long FIELD_ID = 9701L;
    private static final String FIELD_CODE = "twdTestField";
    /** 文档（只用于验证"分类下有文档不能删"），文档表归模块五，这里只造一行最小数据 */
    private static final long DOCUMENT_ID = 9701L;
    private static final String DOC_NO = "TWD-CAT-DOC-001";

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
                + "VALUES (?, '分类测试角色', 'TWD_DOC_ROLE', 4, 1)", ROLE_ID);
        // 复用初始化数据里的「分类管理」菜单：权限标识全局唯一，不能再造一条同样标识的菜单
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)", ROLE_ID, CATEGORY_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '分类测试操作人', 2, 1, 1)", OPERATOR_ID, OPERATOR, PASSWORD_HASH);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '分类测试只读账号', 2, 1, 0)", VIEWER_ID, VIEWER, PASSWORD_HASH);
        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", VIEWER_ID, ROLE_ID);

        jdbcTemplate.update("INSERT INTO doc_version_rule (id, rule_name, rule_code, rule_type, sort_no, status) "
                + "VALUES (?, '测试版本规则', 'TWD_RULE', 1, 1, 1)", RULE_ID);
        jdbcTemplate.update("INSERT INTO doc_version_rule (id, rule_name, rule_code, rule_type, sort_no, status) "
                + "VALUES (?, '停用的测试规则', 'TWD_RULE_DISABLED', 1, 2, 0)", DISABLED_RULE_ID);

        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, "
                + "version_rule_id, status, sort_no) VALUES (?, 0, '测试根分类', ?, ?, 1, 1)",
                ROOT_CATEGORY_ID, ROOT_CODE, RULE_ID);
        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, "
                + "status, sort_no) VALUES (?, ?, '测试子分类', ?, 1, 1)",
                CHILD_CATEGORY_ID, ROOT_CATEGORY_ID, CHILD_CODE);
        jdbcTemplate.update("INSERT INTO doc_category (id, parent_id, category_name, category_code, "
                + "status, sort_no) VALUES (?, 0, '另一个根分类', ?, 1, 2)",
                OTHER_CATEGORY_ID, OTHER_CODE);

        operatorToken = login(OPERATOR, PASSWORD);
        viewerToken = login(VIEWER, PASSWORD);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    /**
     * 清理测试数据。分类要按编码前缀清（用例里会新建分类、并把子分类改过编码），
     * 只删固定主键会留下上一次跑测试产生的孤儿分类，后面断言树结构时就会多出节点。
     */
    private void cleanUp() {
        List<Long> categoryIds = jdbcTemplate.queryForList(
                "SELECT id FROM doc_category WHERE category_code LIKE 'TWD_CAT%'", Long.class);
        jdbcTemplate.update("DELETE FROM doc_document_ext WHERE document_id IN "
                + "(SELECT id FROM doc_document WHERE doc_no LIKE 'TWD-CAT-%')");
        jdbcTemplate.update("DELETE FROM doc_document WHERE doc_no LIKE 'TWD-CAT-%'");
        if (!categoryIds.isEmpty()) {
            categoryIds.forEach(categoryId -> {
                jdbcTemplate.update("DELETE FROM doc_category_field WHERE category_id = ?", categoryId);
                jdbcTemplate.update("DELETE FROM doc_permission_rule WHERE target_type = 1 AND target_id = ?",
                        categoryId);
            });
            jdbcTemplate.update("DELETE FROM doc_category WHERE id IN "
                    + "(" + "?,".repeat(categoryIds.size() - 1) + "?)", categoryIds.toArray());
        }
        jdbcTemplate.update("DELETE FROM doc_version_rule WHERE id IN (?, ?)", RULE_ID, DISABLED_RULE_ID);
        jdbcTemplate.update("DELETE FROM sys_role_menu WHERE role_id = ?", ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (?, ?)", OPERATOR_ID, VIEWER_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?)", OPERATOR_ID, VIEWER_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id = ?", ROLE_ID);
    }

    /* ------------------------------- 分类 ------------------------------- */

    @Test
    @DisplayName("分类树与详情：树按父子挂载并含停用分类，详情带上级名称与版本规则名称")
    void treeAndDetail() throws Exception {
        // 停用的分类也要出现在管理树里，否则没有办法把它改回启用
        jdbcTemplate.update("UPDATE doc_category SET status = 0 WHERE id = ?", OTHER_CATEGORY_ID);

        JsonNode tree = get("/api/doc/categories/tree", operatorToken, HttpStatus.OK).path("data");
        JsonNode root = findNode(tree, ROOT_CATEGORY_ID);
        assertThat(root).isNotNull();
        assertThat(root.path("categoryCode").asText()).isEqualTo(ROOT_CODE);
        assertThat(root.path("children")).hasSize(1);
        assertThat(root.path("children").get(0).path("id").asLong()).isEqualTo(CHILD_CATEGORY_ID);
        JsonNode disabled = findNode(tree, OTHER_CATEGORY_ID);
        assertThat(disabled).isNotNull();
        assertThat(disabled.path("status").asInt()).isZero();

        JsonNode detail = get("/api/doc/categories/" + CHILD_CATEGORY_ID, operatorToken, HttpStatus.OK).path("data");
        assertThat(detail.path("categoryName").asText()).isEqualTo("测试子分类");
        assertThat(detail.path("parentName").asText()).isEqualTo("测试根分类");
        assertThat(detail.path("versionRuleName").isNull()).isTrue();
        assertThat(detail.path("sortNo").asInt()).isEqualTo(1);

        JsonNode rootDetail = get("/api/doc/categories/" + ROOT_CATEGORY_ID, operatorToken, HttpStatus.OK)
                .path("data");
        assertThat(rootDetail.path("parentName").asText()).isEqualTo("根分类");
        assertThat(rootDetail.path("versionRuleName").asText()).isEqualTo("测试版本规则");

        JsonNode notFound = get("/api/doc/categories/99999999", operatorToken, HttpStatus.NOT_FOUND);
        assertThat(notFound.path("message").asText()).contains("分类不存在");
    }

    @Test
    @DisplayName("新增分类：根分类与子分类都能建，编码重复/上级不存在/上级已停用被拒绝")
    void createCategoryValidations() throws Exception {
        JsonNode created = post("/api/doc/categories", Map.of(
                "parentId", ROOT_CATEGORY_ID,
                "categoryName", "新增的子分类",
                "categoryCode", "TWD_CAT_NEW",
                "versionRuleId", RULE_ID,
                "sortNo", 3,
                "status", 1), operatorToken, HttpStatus.OK);
        long newId = created.path("data").asLong();
        assertThat(newId).isPositive();
        Integer parentId = jdbcTemplate.queryForObject("SELECT parent_id FROM doc_category WHERE id = ?",
                Integer.class, newId);
        assertThat(parentId).isEqualTo((int) ROOT_CATEGORY_ID);

        JsonNode duplicate = post("/api/doc/categories", Map.of(
                "categoryName", "编码重复", "categoryCode", ROOT_CODE), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(duplicate.path("message").asText()).contains("分类编码已存在");

        JsonNode badCode = post("/api/doc/categories", Map.of(
                "categoryName", "编码不合法", "categoryCode", "非法 编码"), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(badCode.path("message").asText()).contains("分类编码");

        JsonNode missingName = post("/api/doc/categories", Map.of("categoryCode", "TWD_CAT_NO_NAME"),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(missingName.path("message").asText()).contains("请输入分类名称");

        JsonNode missingParent = post("/api/doc/categories", Map.of(
                "parentId", 99999999, "categoryName", "上级不存在", "categoryCode", "TWD_CAT_NO_PARENT"),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(missingParent.path("message").asText()).contains("分类不存在");

        // 停用的分类下不允许再挂新子类：否则"启用中的分类其祖先链全部启用"这条不变式就断了
        jdbcTemplate.update("UPDATE doc_category SET status = 0 WHERE id = ?", OTHER_CATEGORY_ID);
        JsonNode disabledParent = post("/api/doc/categories", Map.of(
                "parentId", OTHER_CATEGORY_ID, "categoryName", "停用下加子类", "categoryCode", "TWD_CAT_UNDER_OFF"),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(disabledParent.path("message").asText()).contains("上级分类已停用");

        // 版本规则必须存在且启用
        jdbcTemplate.update("UPDATE doc_category SET status = 1 WHERE id = ?", OTHER_CATEGORY_ID);
        JsonNode disabledRule = post("/api/doc/categories", Map.of(
                "parentId", OTHER_CATEGORY_ID, "categoryName", "规则已停用", "categoryCode", "TWD_CAT_BAD_RULE",
                "versionRuleId", DISABLED_RULE_ID), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(disabledRule.path("message").asText()).contains("版本规则已停用");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_category WHERE category_code = ?",
                Integer.class, "TWD_CAT_NEW")).isEqualTo(1);
    }

    @Test
    @DisplayName("编辑分类：改名称/编码/版本规则/排序/状态，停用有启用子分类的分类被拒绝")
    void updateCategoryValidations() throws Exception {
        exchange(HttpMethod.PUT, "/api/doc/categories/" + CHILD_CATEGORY_ID, Map.of(
                "categoryName", "改过的子分类",
                "categoryCode", "TWD_CAT_CHILD_NEW",
                "versionRuleId", RULE_ID,
                "sortNo", 9,
                "status", 1), operatorToken, HttpStatus.OK);
        JsonNode detail = get("/api/doc/categories/" + CHILD_CATEGORY_ID, operatorToken, HttpStatus.OK).path("data");
        assertThat(detail.path("categoryName").asText()).isEqualTo("改过的子分类");
        assertThat(detail.path("categoryCode").asText()).isEqualTo("TWD_CAT_CHILD_NEW");
        assertThat(detail.path("versionRuleName").asText()).isEqualTo("测试版本规则");
        assertThat(detail.path("sortNo").asInt()).isEqualTo(9);

        // 改成别的分类已在用的编码
        JsonNode conflict = exchange(HttpMethod.PUT, "/api/doc/categories/" + CHILD_CATEGORY_ID, Map.of(
                "categoryName", "改过的子分类", "categoryCode", OTHER_CODE, "status", 1),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(conflict.path("message").asText()).contains("分类编码已存在");

        // 停用还有启用子分类的分类 → 拒绝
        JsonNode disabling = exchange(HttpMethod.PUT, "/api/doc/categories/" + ROOT_CATEGORY_ID, Map.of(
                "categoryName", "测试根分类", "categoryCode", ROOT_CODE, "status", 0),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(disabling.path("message").asText()).contains("启用中的子分类");

        // 先停用子分类，再停用根分类就允许了
        exchange(HttpMethod.PUT, "/api/doc/categories/" + CHILD_CATEGORY_ID, Map.of(
                "categoryName", "改过的子分类", "categoryCode", "TWD_CAT_CHILD_NEW", "status", 0),
                operatorToken, HttpStatus.OK);
        exchange(HttpMethod.PUT, "/api/doc/categories/" + ROOT_CATEGORY_ID, Map.of(
                "categoryName", "测试根分类", "categoryCode", ROOT_CODE, "status", 0),
                operatorToken, HttpStatus.OK);
        Integer rootStatus = jdbcTemplate.queryForObject("SELECT status FROM doc_category WHERE id = ?",
                Integer.class, ROOT_CATEGORY_ID);
        assertThat(rootStatus).isZero();
    }

    @Test
    @DisplayName("删除分类：有下级分类或有文档时拒绝，删除时一并清理扩展字段与权限规则")
    void deleteCategoryValidations() throws Exception {
        JsonNode withChildren = exchange(HttpMethod.DELETE, "/api/doc/categories/" + ROOT_CATEGORY_ID, null,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(withChildren.path("message").asText()).contains("下级分类");

        // 子分类没有下级，但挂一个文档后不允许删
        jdbcTemplate.update("INSERT INTO doc_document (id, doc_no, doc_name, category_id, access_policy, "
                + "confidentiality_level, control_level, status, version) "
                + "VALUES (?, ?, '分类删除测试文档', ?, 2, 1, 1, 1, 0)",
                DOCUMENT_ID, DOC_NO, CHILD_CATEGORY_ID);
        JsonNode withDocuments = exchange(HttpMethod.DELETE, "/api/doc/categories/" + CHILD_CATEGORY_ID, null,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(withDocuments.path("message").asText()).contains("文档");

        // 有字段与权限规则时删除：一并清理（它们离不开分类）
        jdbcTemplate.update("INSERT INTO doc_category_field (id, category_id, field_code, field_name, field_type, "
                + "is_required, is_searchable, sort_no, status) VALUES (?, ?, ?, '待删字段', 1, 0, 1, 1, 1)",
                FIELD_ID, OTHER_CATEGORY_ID, FIELD_CODE);
        jdbcTemplate.update("INSERT INTO doc_permission_rule (target_type, target_id, subject_type, subject_id, "
                + "can_view, can_download, can_upload_version, can_edit_meta, can_publish, can_approve, can_void) "
                + "VALUES (1, ?, 2, 2, 1, 0, 0, 0, 0, 0, 0)", OTHER_CATEGORY_ID);

        exchange(HttpMethod.DELETE, "/api/doc/categories/" + OTHER_CATEGORY_ID, null, operatorToken, HttpStatus.OK);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_category WHERE id = ?",
                Integer.class, OTHER_CATEGORY_ID)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_category_field WHERE category_id = ?",
                Integer.class, OTHER_CATEGORY_ID)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_permission_rule "
                + "WHERE target_type = 1 AND target_id = ?", Integer.class, OTHER_CATEGORY_ID)).isZero();
    }

    /* ----------------------------- 扩展字段 ----------------------------- */

    @Test
    @DisplayName("扩展字段：本级与继承同表展示（继承只读），父分类停用字段不再继承")
    void fieldsWithInheritance() throws Exception {
        // 根分类两个字段：一个文本、一个下拉（下拉要带选项）
        long textFieldId = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", Map.of(
                "fieldName", "适用范围", "fieldCode", "twdScope", "fieldType", 1,
                "isRequired", 0, "isSearchable", 1, "sortNo", 1, "status", 1),
                operatorToken, HttpStatus.OK).path("data").asLong();
        long selectFieldId = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", Map.of(
                "fieldName", "密级选项", "fieldCode", "twdLevel", "fieldType", 4,
                "isRequired", 1, "isSearchable", 0, "sortNo", 2,
                "options", List.of("普通", "内部", "机密"), "status", 1),
                operatorToken, HttpStatus.OK).path("data").asLong();
        long childFieldId = post("/api/doc/categories/" + CHILD_CATEGORY_ID + "/fields", Map.of(
                "fieldName", "子分类字段", "fieldCode", "twdChildField", "fieldType", 2,
                "isRequired", 0, "isSearchable", 1, "sortNo", 1, "status", 1),
                operatorToken, HttpStatus.OK).path("data").asLong();

        // 子分类的生效字段：本级在前，然后是继承来的两条
        JsonNode fields = get("/api/doc/categories/" + CHILD_CATEGORY_ID + "/fields", operatorToken, HttpStatus.OK)
                .path("data");
        assertThat(fields).hasSize(3);
        assertThat(fields.get(0).path("id").asLong()).isEqualTo(childFieldId);
        assertThat(fields.get(0).path("inherited").asBoolean()).isFalse();
        assertThat(fields.get(0).path("ownerCategoryName").asText()).isEqualTo("测试子分类");
        assertThat(fields.get(1).path("id").asLong()).isEqualTo(textFieldId);
        assertThat(fields.get(1).path("inherited").asBoolean()).isTrue();
        assertThat(fields.get(1).path("ownerCategoryName").asText()).isEqualTo("测试根分类");
        assertThat(fields.get(2).path("fieldType").asInt()).isEqualTo(4);
        assertThat(fields.get(2).path("options")).hasSize(3);
        assertThat(fields.get(2).path("options").get(2).asText()).isEqualTo("机密");

        // 父分类停用其中一个字段：子分类只继承启用中的那条，自己不过滤
        jdbcTemplate.update("UPDATE doc_category_field SET status = 0 WHERE id = ?", textFieldId);
        JsonNode afterDisable = get("/api/doc/categories/" + CHILD_CATEGORY_ID + "/fields", operatorToken,
                HttpStatus.OK).path("data");
        assertThat(afterDisable).hasSize(2);
        JsonNode rootFields = get("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", operatorToken, HttpStatus.OK)
                .path("data");
        // 本级字段列表里停用的那条仍在（否则就没有入口把它启用回来）
        assertThat(rootFields).hasSize(2);
        assertThat(rootFields.get(0).path("status").asInt()).isZero();
    }

    @Test
    @DisplayName("扩展字段：编码全局唯一且不可改，下拉必须有选项，编辑/启停/删除只对本级字段生效")
    void fieldValidations() throws Exception {
        long fieldId = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", Map.of(
                "fieldName", "编辑测试字段", "fieldCode", FIELD_CODE, "fieldType", 1,
                "sortNo", 1, "status", 1), operatorToken, HttpStatus.OK).path("data").asLong();

        JsonNode duplicateCode = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", Map.of(
                "fieldName", "编码重复", "fieldCode", FIELD_CODE, "fieldType", 1),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(duplicateCode.path("message").asText()).contains("字段编码已存在");

        JsonNode missingCode = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", Map.of(
                "fieldName", "缺编码", "fieldType", 1), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(missingCode.path("message").asText()).contains("请输入字段编码");

        JsonNode selectWithoutOptions = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", Map.of(
                "fieldName", "下拉没选项", "fieldCode", "twdNoOptions", "fieldType", 4),
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(selectWithoutOptions.path("message").asText()).contains("至少配置一个选项");

        // 编辑：编码不参与（传了也不改），类型改成下拉要带选项
        exchange(HttpMethod.PUT, "/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields/" + fieldId, Map.of(
                "fieldName", "改过的字段", "fieldCode", "twdRenamed", "fieldType", 4,
                "isRequired", 1, "isSearchable", 0, "sortNo", 5,
                "options", List.of("甲", "乙"), "status", 1), operatorToken, HttpStatus.OK);
        JsonNode afterUpdate = get("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", operatorToken, HttpStatus.OK)
                .path("data").get(0);
        assertThat(afterUpdate.path("fieldName").asText()).isEqualTo("改过的字段");
        assertThat(afterUpdate.path("fieldCode").asText()).isEqualTo(FIELD_CODE);
        assertThat(afterUpdate.path("fieldType").asInt()).isEqualTo(4);
        assertThat(afterUpdate.path("isRequired").asInt()).isEqualTo(1);
        assertThat(afterUpdate.path("options")).hasSize(2);

        // 继承字段只读：编辑与删除都要被拒绝
        jdbcTemplate.update("UPDATE doc_category SET parent_id = ? WHERE id = ?", ROOT_CATEGORY_ID, CHILD_CATEGORY_ID);
        JsonNode inheritedUpdate = exchange(HttpMethod.PUT,
                "/api/doc/categories/" + CHILD_CATEGORY_ID + "/fields/" + fieldId,
                Map.of("fieldName", "改名", "fieldType", 1), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(inheritedUpdate.path("message").asText()).contains("继承");
        JsonNode inheritedDelete = exchange(HttpMethod.DELETE,
                "/api/doc/categories/" + CHILD_CATEGORY_ID + "/fields/" + fieldId, null,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(inheritedDelete.path("message").asText()).contains("继承");

        // 启停
        exchange(HttpMethod.PUT, "/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields/" + fieldId + "/status",
                Map.of("status", 0), operatorToken, HttpStatus.OK);
        Integer status = jdbcTemplate.queryForObject("SELECT status FROM doc_category_field WHERE id = ?",
                Integer.class, fieldId);
        assertThat(status).isZero();

        // 已有文档录过值 → 拒绝删除
        jdbcTemplate.update("INSERT INTO doc_document (id, doc_no, doc_name, category_id, access_policy, "
                + "confidentiality_level, control_level, status, version) "
                + "VALUES (?, ?, '字段值测试文档', ?, 2, 1, 1, 1, 0)",
                DOCUMENT_ID, DOC_NO, ROOT_CATEGORY_ID);
        jdbcTemplate.update("INSERT INTO doc_document_ext (document_id, field_id, field_value) VALUES (?, ?, '甲')",
                DOCUMENT_ID, fieldId);
        JsonNode deleteWithValues = exchange(HttpMethod.DELETE,
                "/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields/" + fieldId, null,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(deleteWithValues.path("message").asText()).contains("改为停用");

        // 清掉值后可以删除
        jdbcTemplate.update("DELETE FROM doc_document_ext WHERE field_id = ?", fieldId);
        exchange(HttpMethod.DELETE, "/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields/" + fieldId, null,
                operatorToken, HttpStatus.OK);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_category_field WHERE id = ?",
                Integer.class, fieldId)).isZero();
    }

    /* ----------------------------- 分类权限 ----------------------------- */

    @Test
    @DisplayName("分类权限：添加后列表带主体名称，同一主体重复添加与越界删除被拒绝")
    void permissionRules() throws Exception {
        JsonNode added = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/permissions", Map.of(
                "subjectType", 2, "subjectId", 2, "canView", 1, "canDownload", 1),
                operatorToken, HttpStatus.OK);
        long ruleId = added.path("data").asLong();
        assertThat(ruleId).isPositive();

        JsonNode rules = get("/api/doc/categories/" + ROOT_CATEGORY_ID + "/permissions", operatorToken, HttpStatus.OK)
                .path("data");
        assertThat(rules).hasSize(1);
        assertThat(rules.get(0).path("subjectName").asText()).isEqualTo("技术部");
        assertThat(rules.get(0).path("subjectCode").asText()).isEqualTo("TECH");
        assertThat(rules.get(0).path("canView").asInt()).isEqualTo(1);
        assertThat(rules.get(0).path("canDownload").asInt()).isEqualTo(1);
        // 没传的动作按否处理
        assertThat(rules.get(0).path("canPublish").asInt()).isZero();

        JsonNode duplicate = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/permissions", Map.of(
                "subjectType", 2, "subjectId", 2), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(duplicate.path("message").asText()).contains("已配置过权限");

        JsonNode missingSubject = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/permissions", Map.of(
                "subjectType", 2, "subjectId", 99999999), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(missingSubject.path("message").asText()).contains("不存在或已停用");

        JsonNode badSubjectType = post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/permissions", Map.of(
                "subjectType", 9, "subjectId", 2), operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(badSubjectType.path("message").asText()).contains("主体类型不正确");

        // 删别的分类上的规则：拒绝
        JsonNode crossDelete = exchange(HttpMethod.DELETE,
                "/api/doc/categories/" + CHILD_CATEGORY_ID + "/permissions/" + ruleId, null,
                operatorToken, HttpStatus.BAD_REQUEST);
        assertThat(crossDelete.path("message").asText()).contains("不属于当前分类");

        exchange(HttpMethod.DELETE, "/api/doc/categories/" + ROOT_CATEGORY_ID + "/permissions/" + ruleId, null,
                operatorToken, HttpStatus.OK);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM doc_permission_rule WHERE id = ?",
                Integer.class, ruleId)).isZero();

        // 主体候选项：角色 / 部门 / 用户三类都能取到
        JsonNode depts = get("/api/doc/permission-subjects?subjectType=2", operatorToken, HttpStatus.OK).path("data");
        assertThat(depts.size()).isGreaterThanOrEqualTo(2);
        JsonNode roles = get("/api/doc/permission-subjects?subjectType=1", operatorToken, HttpStatus.OK).path("data");
        assertThat(roles.size()).isGreaterThanOrEqualTo(1);
        JsonNode users = get("/api/doc/permission-subjects?subjectType=3&keyword=twd_doc_operator", operatorToken,
                HttpStatus.OK).path("data");
        assertThat(users).hasSize(1);
        assertThat(users.get(0).path("name").asText()).isEqualTo("分类测试操作人");
    }

    /* ----------------------------- 权限拦截 ----------------------------- */

    @Test
    @DisplayName("权限：只有分类查看权限的账号读得到树与详情，写接口一律 403")
    void writeOperationsRequirePermission() throws Exception {
        JsonNode tree = get("/api/doc/categories/tree", viewerToken, HttpStatus.OK).path("data");
        assertThat(tree.size()).isGreaterThanOrEqualTo(2);
        get("/api/doc/categories/" + ROOT_CATEGORY_ID, viewerToken, HttpStatus.OK);
        get("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields", viewerToken, HttpStatus.OK);
        get("/api/doc/categories/" + ROOT_CATEGORY_ID + "/permissions", viewerToken, HttpStatus.OK);

        post("/api/doc/categories", Map.of("categoryName", "越权新增", "categoryCode", "TWD_NO_AUTH"),
                viewerToken, HttpStatus.FORBIDDEN);
        exchange(HttpMethod.PUT, "/api/doc/categories/" + ROOT_CATEGORY_ID,
                Map.of("categoryName", "越权改名", "categoryCode", ROOT_CODE), viewerToken, HttpStatus.FORBIDDEN);
        exchange(HttpMethod.DELETE, "/api/doc/categories/" + ROOT_CATEGORY_ID, null, viewerToken,
                HttpStatus.FORBIDDEN);
        post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/fields",
                Map.of("fieldName", "越权字段", "fieldCode", "twdNoAuth", "fieldType", 1), viewerToken,
                HttpStatus.FORBIDDEN);
        post("/api/doc/categories/" + ROOT_CATEGORY_ID + "/permissions",
                Map.of("subjectType", 2, "subjectId", 2), viewerToken, HttpStatus.FORBIDDEN);
        get("/api/doc/permission-subjects?subjectType=2", viewerToken, HttpStatus.FORBIDDEN);
        get("/api/doc/version-rules/options", viewerToken, HttpStatus.OK);
    }

    /* ------------------------------- 请求方法 ------------------------------- */

    private JsonNode findNode(JsonNode nodes, long id) {
        for (JsonNode node : nodes) {
            if (node.path("id").asLong() == id) {
                return node;
            }
            JsonNode found = node.path("children").isArray() ? findNode(node.path("children"), id) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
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
