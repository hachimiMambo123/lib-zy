package com.twd.doccenter.module.system;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.security.LoginSessionStore;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 模块三（系统管理）的本地环境接口测试：跑真实的 HTTP + MySQL + Redis 链路，
 * 覆盖用户、部门、菜单、角色、系统配置五块的主要分支与权限拦截。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9901 起的固定主键、用户名统一带 {@code twd_} 前缀，只增删自己造的行，
 * 不触碰初始化数据里的 admin / zhangsan。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class SystemApiTest {

    /** 明文 123456 的 BCrypt 密文 */
    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    /** 测试用操作人：系统超管，跳过权限标识校验 */
    private static final long OPERATOR_ID = 9901L;
    private static final String OPERATOR = "twd_sys_operator";
    /** 测试用普通账号：验证停用、重置密码、删除、无权限拦截 */
    private static final long TARGET_ID = 9902L;
    private static final String TARGET = "twd_sys_target";

    private static final long ROOT_DEPT_ID = 9901L;
    private static final long CHILD_DEPT_ID = 9902L;
    private static final long ROLE_ID = 9901L;
    private static final String ROLE_CODE = "TWD_SYS_ROLE";
    private static final long DIR_MENU_ID = 9901L;
    private static final long MENU_ID = 9902L;
    private static final long CHILD_MENU_ID = 9903L;
    private static final long CONFIG_ID = 9901L;
    private static final String CONFIG_KEY = "twd.sys.test";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private LoginSessionStore loginSessionStore;

    private String operatorToken;

    @BeforeEach
    void setUp() throws Exception {
        cleanUp();
        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, 0, '测试总公司', 'TWD_HQ', 1, 1)", ROOT_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_dept (id, parent_id, dept_name, dept_code, sort_no, status) "
                + "VALUES (?, ?, '测试子部门', 'TWD_SUB', 1, 1)", CHILD_DEPT_ID, ROOT_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_role (id, role_name, role_code, data_scope, status) "
                + "VALUES (?, '测试角色', ?, 4, 1)", ROLE_ID, ROLE_CODE);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '测试操作人', ?, 1, 1)", OPERATOR_ID, OPERATOR, PASSWORD_HASH, CHILD_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin) "
                + "VALUES (?, ?, ?, '测试目标账号', ?, 1, 0)", TARGET_ID, TARGET, PASSWORD_HASH, CHILD_DEPT_ID);
        jdbcTemplate.update("INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, "
                + "permission_code, sort_no, visible, status) VALUES (?, 0, '测试目录', 1, '/twd-test', NULL, "
                + "'twd:test', 1, 1, 1)", DIR_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, "
                + "permission_code, sort_no, visible, status) VALUES (?, ?, '测试菜单', 2, '/twd-test/list', "
                + "'twd/test/index', 'twd:test:view', 1, 1, 1)", MENU_ID, DIR_MENU_ID);
        jdbcTemplate.update("INSERT INTO sys_config (id, config_key, config_name, config_value, value_type, status) "
                + "VALUES (?, ?, '测试配置', '1', 2, 1)", CONFIG_ID, CONFIG_KEY);

        operatorToken = login(OPERATOR, PASSWORD);
    }

    @AfterEach
    void tearDown() {
        cleanUp();
    }

    private void cleanUp() {
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (?, ?) OR role_id = ?",
                OPERATOR_ID, TARGET_ID, ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_role_menu WHERE role_id = ? OR menu_id IN (?, ?, ?)",
                ROLE_ID, DIR_MENU_ID, MENU_ID, CHILD_MENU_ID);
        jdbcTemplate.update("DELETE FROM sys_role_dept_scope WHERE role_id = ? OR dept_id IN (?, ?)",
                ROLE_ID, ROOT_DEPT_ID, CHILD_DEPT_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?)", OPERATOR_ID, TARGET_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id = ?", ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_menu WHERE id IN (?, ?, ?)", DIR_MENU_ID, MENU_ID, CHILD_MENU_ID);
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id IN (?, ?)", CHILD_DEPT_ID, ROOT_DEPT_ID);
        jdbcTemplate.update("DELETE FROM sys_config WHERE id = ?", CONFIG_ID);
        // 停用等操作留的操作日志按"只增不删"的规则保留，不做清理
    }

    @Test
    @DisplayName("用户分页查询：按账号、姓名、部门、状态组合筛选")
    void pageUsersSupportsFilters() throws Exception {
        JsonNode all = get("/api/system/users?pageNum=1&pageSize=50", HttpStatus.OK).path("data");
        assertThat(all.path("total").asLong()).isGreaterThanOrEqualTo(2);

        JsonNode byName = get("/api/system/users?pageNum=1&pageSize=50&realName=测试目标", HttpStatus.OK).path("data");
        assertThat(byName.path("total").asLong()).isEqualTo(1);
        assertThat(byName.path("records").get(0).path("username").asText()).isEqualTo(TARGET);

        JsonNode byDept = get("/api/system/users?pageNum=1&pageSize=50&deptId=" + ROOT_DEPT_ID, HttpStatus.OK)
                .path("data");
        assertThat(byDept.path("total").asLong()).isZero();

        JsonNode byStatus = get("/api/system/users?pageNum=1&pageSize=50&status=0&username=" + TARGET, HttpStatus.OK)
                .path("data");
        assertThat(byStatus.path("total").asLong()).isZero();

        // 列表不返回密码字段
        assertThat(byName.path("records").get(0).has("password")).isFalse();
    }

    @Test
    @DisplayName("新增用户：默认密码可登录，账号重复被拒绝")
    void createUserUsesDefaultPasswordAndRejectsDuplicate() throws Exception {
        Map<String, Object> body = Map.of(
                "username", "twd_sys_newbie",
                "realName", "新建账号",
                "mobile", "13900000009",
                "email", "newbie@example.com",
                "deptId", CHILD_DEPT_ID,
                "roleIds", List.of(ROLE_ID));
        JsonNode created = exchange(HttpMethod.POST, "/api/system/users", body, HttpStatus.OK);
        long newUserId = created.path("data").asLong();
        assertThat(newUserId).isPositive();

        // 新增即绑定角色，且状态默认启用
        Integer roleCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role WHERE user_id = ?", Integer.class, newUserId);
        assertThat(roleCount).isEqualTo(1);

        try {
            assertThat(login("twd_sys_newbie", "123456")).isNotBlank();

            JsonNode duplicate = exchange(HttpMethod.POST, "/api/system/users", body, HttpStatus.BAD_REQUEST);
            assertThat(duplicate.path("message").asText()).contains("登录账号已存在");

            // 手机号格式不合法由参数校验挡下
            Map<String, Object> badMobile = Map.of("username", "twd_sys_bad", "realName", "格式错误",
                    "mobile", "12345");
            JsonNode invalid = exchange(HttpMethod.POST, "/api/system/users", badMobile, HttpStatus.BAD_REQUEST);
            assertThat(invalid.path("message").asText()).contains("手机号格式不正确");
        } finally {
            jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id = ?", newUserId);
            jdbcTemplate.update("DELETE FROM sys_user WHERE id = ?", newUserId);
        }
    }

    @Test
    @DisplayName("编辑用户：能改所属部门，详情回显部门名称")
    void updateUserChangesDept() throws Exception {
        Map<String, Object> body = Map.of(
                "realName", "改过的姓名",
                "deptId", ROOT_DEPT_ID,
                "status", 1,
                "roleIds", List.of(ROLE_ID));
        exchange(HttpMethod.PUT, "/api/system/users/" + TARGET_ID, body, HttpStatus.OK);

        JsonNode detail = get("/api/system/users/" + TARGET_ID, HttpStatus.OK).path("data");
        assertThat(detail.path("realName").asText()).isEqualTo("改过的姓名");
        assertThat(detail.path("deptName").asText()).isEqualTo("测试总公司");
        assertThat(detail.path("roleIds").get(0).asLong()).isEqualTo(ROLE_ID);
    }

    @Test
    @DisplayName("编辑用户：只改联系资料不动会话，改姓名就地刷新，改部门立即失效")
    void updateUserInvalidatesSessionsOnlyOnIdentityChange() throws Exception {
        String userToken = login(TARGET, PASSWORD);

        // 只改手机号 / 邮箱 / 岗位：会话里没有这些字段，登录态不受影响
        exchange(HttpMethod.PUT, "/api/system/users/" + TARGET_ID, Map.of(
                "realName", "测试目标账号",
                "mobile", "13900000008",
                "email", "target@example.com",
                "jobTitle", "工程师",
                "deptId", CHILD_DEPT_ID,
                "status", 1,
                "roleIds", List.of()), HttpStatus.OK);
        assertThat(getWithToken("/api/auth/me", userToken, HttpStatus.OK)).isNotNull();

        // 改姓名：旧令牌仍可用，会话里的姓名就地刷新（顶部用户区展示的就是它）
        exchange(HttpMethod.PUT, "/api/system/users/" + TARGET_ID, Map.of(
                "realName", "改过的目标账号",
                "deptId", CHILD_DEPT_ID,
                "status", 1,
                "roleIds", List.of()), HttpStatus.OK);
        JsonNode me = getWithToken("/api/auth/me", userToken, HttpStatus.OK).path("data");
        assertThat(me.path("realName").asText()).isEqualTo("改过的目标账号");

        // 改部门：部门缓存在会话里，旧令牌立即失效
        exchange(HttpMethod.PUT, "/api/system/users/" + TARGET_ID, Map.of(
                "realName", "改过的目标账号",
                "deptId", ROOT_DEPT_ID,
                "status", 1,
                "roleIds", List.of()), HttpStatus.OK);
        getWithToken("/api/auth/me", userToken, HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("分配角色后该用户旧会话立即失效，需重新登录")
    void assignRolesInvalidatesSessions() throws Exception {
        String userToken = login(TARGET, PASSWORD);
        assertThat(getWithToken("/api/auth/me", userToken, HttpStatus.OK)).isNotNull();

        exchange(HttpMethod.PUT, "/api/system/users/" + TARGET_ID + "/roles",
                Map.of("roleIds", List.of(ROLE_ID)), HttpStatus.OK);

        getWithToken("/api/auth/me", userToken, HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("停用账号：不能登录，旧会话失效；自己不能停用自己")
    void disableUserBlocksLoginAndInvalidatesSessions() throws Exception {
        String userToken = login(TARGET, PASSWORD);

        exchange(HttpMethod.PUT, "/api/system/users/" + TARGET_ID + "/status",
                Map.of("status", 0), HttpStatus.OK);

        getWithToken("/api/auth/me", userToken, HttpStatus.UNAUTHORIZED);

        JsonNode loginResponse = post("/api/auth/login", Map.of("username", TARGET, "password", PASSWORD),
                HttpStatus.BAD_REQUEST);
        assertThat(loginResponse.path("message").asText()).contains("账号已停用");

        JsonNode self = exchange(HttpMethod.PUT, "/api/system/users/" + OPERATOR_ID + "/status",
                Map.of("status", 0), HttpStatus.BAD_REQUEST);
        assertThat(self.path("message").asText()).contains("不能停用当前登录账号");
    }

    @Test
    @DisplayName("重置密码：密码回到默认值，旧会话失效；不能重置自己的密码")
    void resetPasswordRestoresDefaultPassword() throws Exception {
        jdbcTemplate.update("UPDATE sys_user SET password = ? WHERE id = ?", PASSWORD_HASH, TARGET_ID);
        String userToken = login(TARGET, PASSWORD);

        exchange(HttpMethod.PUT, "/api/system/users/" + TARGET_ID + "/password/reset", null, HttpStatus.OK);

        getWithToken("/api/auth/me", userToken, HttpStatus.UNAUTHORIZED);
        assertThat(login(TARGET, "123456")).isNotBlank();

        JsonNode self = exchange(HttpMethod.PUT, "/api/system/users/" + OPERATOR_ID + "/password/reset",
                null, HttpStatus.BAD_REQUEST);
        assertThat(self.path("message").asText()).contains("个人中心");
    }

    @Test
    @DisplayName("删除用户：被部门负责人引用时拒绝，解除引用后可删除")
    void deleteUserChecksReferences() throws Exception {
        jdbcTemplate.update("UPDATE sys_dept SET leader_user_id = ? WHERE id = ?", TARGET_ID, CHILD_DEPT_ID);

        JsonNode blocked = exchange(HttpMethod.DELETE, "/api/system/users/" + TARGET_ID, null,
                HttpStatus.BAD_REQUEST);
        assertThat(blocked.path("message").asText()).contains("部门负责人");

        jdbcTemplate.update("UPDATE sys_dept SET leader_user_id = NULL WHERE id = ?", CHILD_DEPT_ID);
        exchange(HttpMethod.DELETE, "/api/system/users/" + TARGET_ID, null, HttpStatus.OK);
        Integer left = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_user WHERE id = ?",
                Integer.class, TARGET_ID);
        assertThat(left).isZero();
    }

    @Test
    @DisplayName("部门：新增下级、有下级时不能删除、停用不级联")
    void deptCrudRespectsHierarchy() throws Exception {
        JsonNode tree = get("/api/system/depts/tree", HttpStatus.OK).path("data");
        JsonNode testRoot = findNode(tree, ROOT_DEPT_ID);
        assertThat(testRoot).isNotNull();
        assertThat(testRoot.path("children").get(0).path("deptName").asText()).isEqualTo("测试子部门");

        JsonNode blocked = exchange(HttpMethod.DELETE, "/api/system/depts/" + ROOT_DEPT_ID, null,
                HttpStatus.BAD_REQUEST);
        assertThat(blocked.path("message").asText()).contains("下级部门");

        exchange(HttpMethod.PUT, "/api/system/depts/" + ROOT_DEPT_ID + "/status", Map.of("status", 0),
                HttpStatus.OK);
        Integer childStatus = jdbcTemplate.queryForObject("SELECT status FROM sys_dept WHERE id = ?",
                Integer.class, CHILD_DEPT_ID);
        assertThat(childStatus).isEqualTo(1);

        // 上级部门不能选自己或自己的下级
        JsonNode selfParent = exchange(HttpMethod.PUT, "/api/system/depts/" + ROOT_DEPT_ID,
                Map.of("deptName", "测试总公司", "parentId", CHILD_DEPT_ID), HttpStatus.BAD_REQUEST);
        assertThat(selfParent.path("message").asText()).contains("下级部门");

        Map<String, Object> leaderUpdate = Map.of("deptName", "测试子部门", "parentId", ROOT_DEPT_ID,
                "leaderUserId", TARGET_ID, "status", 1);
        exchange(HttpMethod.PUT, "/api/system/depts/" + CHILD_DEPT_ID, leaderUpdate, HttpStatus.OK);
        Integer roleCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role ur JOIN sys_role r ON r.id = ur.role_id "
                        + "WHERE ur.user_id = ? AND r.role_code = 'DEPT_ADMIN'", Integer.class, TARGET_ID);
        assertThat(roleCount).isEqualTo(1);

        exchange(HttpMethod.PUT, "/api/system/depts/" + CHILD_DEPT_ID, leaderUpdate, HttpStatus.OK);
        Integer duplicateRoleCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role ur JOIN sys_role r ON r.id = ur.role_id "
                        + "WHERE ur.user_id = ? AND r.role_code = 'DEPT_ADMIN'", Integer.class, TARGET_ID);
        assertThat(duplicateRoleCount).isEqualTo(1);
    }

    @Test
    @DisplayName("菜单：权限标识唯一、有下级不能删除、删除同时清理角色授权")
    void menuCrudValidatesPermissionCodeAndChildren() throws Exception {
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)", ROLE_ID, MENU_ID);

        JsonNode duplicate = exchange(HttpMethod.POST, "/api/system/menus",
                Map.of("menuName", "重复权限菜单", "menuType", 3, "permissionCode", "twd:test:view"),
                HttpStatus.BAD_REQUEST);
        assertThat(duplicate.path("message").asText()).contains("权限标识已存在");

        JsonNode blocked = exchange(HttpMethod.DELETE, "/api/system/menus/" + DIR_MENU_ID, null,
                HttpStatus.BAD_REQUEST);
        assertThat(blocked.path("message").asText()).contains("下级菜单");

        exchange(HttpMethod.DELETE, "/api/system/menus/" + MENU_ID, null, HttpStatus.OK);
        Integer grants = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_menu WHERE menu_id = ?", Integer.class, MENU_ID);
        assertThat(grants).isZero();
    }

    @Test
    @DisplayName("角色：分配菜单与部门范围整表覆盖；有用户绑定时不能删除")
    void roleAssignmentsAreReplacedWholesale() throws Exception {
        exchange(HttpMethod.PUT, "/api/system/roles/" + ROLE_ID + "/menus",
                Map.of("menuIds", List.of(DIR_MENU_ID, MENU_ID)), HttpStatus.OK);
        JsonNode menus = get("/api/system/roles/" + ROLE_ID + "/menus", HttpStatus.OK).path("data");
        assertThat(menus).hasSize(2);

        exchange(HttpMethod.PUT, "/api/system/roles/" + ROLE_ID + "/menus",
                Map.of("menuIds", List.of(MENU_ID)), HttpStatus.OK);
        JsonNode afterReplace = get("/api/system/roles/" + ROLE_ID + "/menus", HttpStatus.OK).path("data");
        assertThat(afterReplace).hasSize(1);

        exchange(HttpMethod.PUT, "/api/system/roles/" + ROLE_ID + "/dept-scopes",
                Map.of("deptIds", List.of(ROOT_DEPT_ID, CHILD_DEPT_ID)), HttpStatus.OK);
        JsonNode scopes = get("/api/system/roles/" + ROLE_ID + "/dept-scopes", HttpStatus.OK).path("data");
        assertThat(scopes).hasSize(2);

        // 不存在的菜单ID整体拒绝，不产生半套授权
        JsonNode invalidMenu = exchange(HttpMethod.PUT, "/api/system/roles/" + ROLE_ID + "/menus",
                Map.of("menuIds", List.of(999999L)), HttpStatus.BAD_REQUEST);
        assertThat(invalidMenu.path("message").asText()).contains("菜单不存在");

        jdbcTemplate.update("INSERT INTO sys_user_role (user_id, role_id) VALUES (?, ?)", TARGET_ID, ROLE_ID);
        JsonNode blocked = exchange(HttpMethod.DELETE, "/api/system/roles/" + ROLE_ID, null,
                HttpStatus.BAD_REQUEST);
        assertThat(blocked.path("message").asText()).contains("用户使用");
    }

    @Test
    @DisplayName("角色：自定义部门范围时至少选一个部门")
    void customDeptScopeRequiresAtLeastOneDept() throws Exception {
        exchange(HttpMethod.PUT, "/api/system/roles/" + ROLE_ID,
                Map.of("roleName", "测试角色", "roleCode", ROLE_CODE, "dataScope", 5, "status", 1),
                HttpStatus.OK);

        JsonNode empty = exchange(HttpMethod.PUT, "/api/system/roles/" + ROLE_ID + "/dept-scopes",
                Map.of("deptIds", List.of()), HttpStatus.BAD_REQUEST);
        assertThat(empty.path("message").asText()).contains("至少需要选择一个部门");

        exchange(HttpMethod.PUT, "/api/system/roles/" + ROLE_ID + "/dept-scopes",
                Map.of("deptIds", List.of(ROOT_DEPT_ID)), HttpStatus.OK);
    }

    @Test
    @DisplayName("系统配置：配置值按值类型校验，键唯一")
    void configValueIsValidatedByType() throws Exception {
        JsonNode notNumber = exchange(HttpMethod.POST, "/api/system/configs",
                Map.of("configKey", "twd.sys.number", "configName", "数字配置", "valueType", 2, "configValue", "abc"),
                HttpStatus.BAD_REQUEST);
        assertThat(notNumber.path("message").asText()).contains("必须是数字");

        JsonNode notBoolean = exchange(HttpMethod.POST, "/api/system/configs",
                Map.of("configKey", "twd.sys.flag", "configName", "布尔配置", "valueType", 3, "configValue", "yes"),
                HttpStatus.BAD_REQUEST);
        assertThat(notBoolean.path("message").asText()).contains("true 或 false");

        JsonNode notJson = exchange(HttpMethod.POST, "/api/system/configs",
                Map.of("configKey", "twd.sys.json", "configName", "JSON配置", "valueType", 4,
                        "configValue", "{bad json"),
                HttpStatus.BAD_REQUEST);
        assertThat(notJson.path("message").asText()).contains("合法的 JSON");

        JsonNode duplicateKey = exchange(HttpMethod.POST, "/api/system/configs",
                Map.of("configKey", CONFIG_KEY, "configName", "重复键", "valueType", 1, "configValue", "x"),
                HttpStatus.BAD_REQUEST);
        assertThat(duplicateKey.path("message").asText()).contains("配置键已存在");

        exchange(HttpMethod.PUT, "/api/system/configs/" + CONFIG_ID, Map.of("configKey", CONFIG_KEY,
                "configName", "测试配置改", "valueType", 4, "configValue", "{\"enabled\":true}", "status", 0),
                HttpStatus.OK);
        String value = jdbcTemplate.queryForObject("SELECT config_value FROM sys_config WHERE id = ?",
                String.class, CONFIG_ID);
        assertThat(value).isEqualTo("{\"enabled\":true}");
    }

    @Test
    @DisplayName("没有权限标识的会话调用系统管理接口返回 403（服务端拦截，不靠前端隐藏）")
    void endpointsRequirePermissionCodes() throws Exception {
        // 让目标账号登录，但它的角色不授任何系统管理权限
        String userToken = login(TARGET, PASSWORD);

        assertThat(getWithToken("/api/system/depts/tree", userToken, HttpStatus.FORBIDDEN)).isNotNull();
        assertThat(getWithToken("/api/system/menus/tree", userToken, HttpStatus.FORBIDDEN)).isNotNull();
        assertThat(getWithToken("/api/system/roles?pageNum=1&pageSize=10", userToken, HttpStatus.FORBIDDEN))
                .isNotNull();
        assertThat(getWithToken("/api/system/configs?pageNum=1&pageSize=10", userToken, HttpStatus.FORBIDDEN))
                .isNotNull();
    }

    @Test
    @DisplayName("用户导入：整批校验通过才写入；账号重复时整批不导入并给出逐行原因")
    void importUsersIsAllOrNothing() throws Exception {
        // 上一轮若在断言处失败，导入产生的账号会被留在库里，这里先清一遍保证可重复执行
        deleteImportedUsers();
        byte[] okFile = buildWorkbook(List.of(
                List.of("登录账号", "真实姓名", "手机号", "邮箱", "部门", "岗位/职务", "角色", "备注"),
                List.of("twd_sys_imp1", "导入账号一", "13900000011", "imp1@example.com", "测试子部门", "工程师", "测试角色", "备注一"),
                List.of("twd_sys_imp2", "导入账号二", "", "", "测试子部门", "", "测试角色", "")));
        JsonNode ok = importFile(okFile);
        assertThat(ok.path("data").path("successCount").asInt()).as("导入结果 %s", ok).isEqualTo(2);
        assertThat(ok.path("data").path("failureCount").asInt()).isZero();
        assertThat(login("twd_sys_imp1", "123456")).isNotBlank();

        try {
            // 第二行账号与库里重复、第三行缺少姓名、第四行表格内重复：整批不导入，逐行返回原因
            byte[] badFile = buildWorkbook(List.of(
                    List.of("登录账号", "真实姓名"),
                    List.of("twd_sys_imp3", "导入账号三"),
                    List.of("twd_sys_imp1", "与库里重复"),
                    List.of("twd_sys_imp4", ""),
                    List.of("twd_sys_imp3", "表格内重复")));
            JsonNode bad = importFile(badFile);
            assertThat(bad.path("data").path("successCount").asInt()).isZero();
            assertThat(bad.path("data").path("failureCount").asInt()).isEqualTo(3);
            assertThat(bad.path("data").path("errors").toString())
                    .contains("登录账号已存在", "缺少真实姓名", "表格内登录账号重复");
            Integer imported = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM sys_user WHERE username = 'twd_sys_imp3'", Integer.class);
            assertThat(imported).isZero();
        } finally {
            deleteImportedUsers();
        }
    }

    private void deleteImportedUsers() {
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN "
                + "(SELECT id FROM sys_user WHERE username LIKE 'twd_sys_imp%')");
        jdbcTemplate.update("DELETE FROM sys_user WHERE username LIKE 'twd_sys_imp%'");
    }

    /** 在（可能多层嵌套的）菜单/部门树里按ID找节点 */
    private JsonNode findNode(JsonNode nodes, long id) {
        for (JsonNode node : nodes) {
            if (node.path("id").asLong() == id) {
                return node;
            }
            JsonNode found = findNode(node.path("children"), id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /* ------------------------------- 请求方法 ------------------------------- */

    private byte[] buildWorkbook(List<List<String>> rows) throws Exception {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("用户");
            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                Row row = sheet.createRow(rowIndex);
                List<String> values = rows.get(rowIndex);
                for (int cellIndex = 0; cellIndex < values.size(); cellIndex++) {
                    row.createCell(cellIndex).setCellValue(values.get(cellIndex));
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private JsonNode importFile(byte[] content) throws Exception {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return "users.xlsx";
            }
        });
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(operatorToken);
        ResponseEntity<String> response = restTemplate.postForEntity("/api/system/users/import",
                new HttpEntity<>(body, headers), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return objectMapper.readTree(response.getBody());
    }

    private String login(String username, String password) throws Exception {
        JsonNode body = post("/api/auth/login", Map.of("username", username, "password", password), HttpStatus.OK);
        return body.path("data").path("token").asText();
    }

    private JsonNode get(String url, HttpStatus expected) throws Exception {
        return exchangeWithToken(HttpMethod.GET, url, null, operatorToken, expected);
    }

    private JsonNode getWithToken(String url, String token, HttpStatus expected) throws Exception {
        return exchangeWithToken(HttpMethod.GET, url, null, token, expected);
    }

    private JsonNode post(String url, Object body, HttpStatus expected) throws Exception {
        return exchangeWithToken(HttpMethod.POST, url, body, null, expected);
    }

    private JsonNode exchange(HttpMethod method, String url, Object body, HttpStatus expected) throws Exception {
        return exchangeWithToken(method, url, body, operatorToken, expected);
    }

    private JsonNode exchangeWithToken(HttpMethod method, String url, Object body, String token,
                                       HttpStatus expected) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        String payload = body == null ? null : objectMapper.writeValueAsString(body);
        ResponseEntity<String> response = restTemplate.exchange(url, method, new HttpEntity<>(payload, headers),
                String.class);
        assertThat(response.getStatusCode())
                .as("url=%s body=%s response=%s", url, payload, response.getBody())
                .isEqualTo(expected);
        return objectMapper.readTree(response.getBody());
    }
}
