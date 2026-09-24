package com.twd.doccenter.module.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.security.JwtTokenProvider;
import com.twd.doccenter.security.LoginSessionStore;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 登录认证接口的本地环境测试：跑真实的 HTTP + MySQL + Redis 链路，验证
 * 登录校验、登录日志、会话与权限加载、退出登录。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过，显式开启再跑：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>测试数据用 9001 起的固定主键，只增删自己造的那几行（用户名统一带 {@code twd_} 前缀），
 * 不触碰初始化数据里的 admin / zhangsan。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class AuthApiTest {

    /** 明文 123456 的 BCrypt 密文 */
    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";

    private static final long USER_ID = 9001L;
    private static final long DISABLED_USER_ID = 9002L;
    private static final String USERNAME = "twd_auth_user";
    private static final String DISABLED_USERNAME = "twd_auth_disabled";
    private static final String MISSING_USERNAME = "twd_auth_missing";

    private static final long ROLE_ID = 9001L;
    private static final long DISABLED_ROLE_ID = 9002L;

    private static final long DIR_MENU_ID = 9101L;
    private static final long MENU_ID = 9102L;
    private static final long BUTTON_MENU_ID = 9103L;
    private static final long DISABLED_MENU_ID = 9104L;
    private static final long DISABLED_ROLE_MENU_ID = 9105L;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private LoginSessionStore loginSessionStore;

    private final List<String> issuedTokenIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        cleanUp();
        jdbcTemplate.update("""
                INSERT INTO sys_user (id, username, password, real_name, dept_id, status, is_admin)
                VALUES (?, ?, ?, '联调用户', 1, 1, 0), (?, ?, ?, '停用用户', 1, 0, 0)
                """, USER_ID, USERNAME, PASSWORD_HASH, DISABLED_USER_ID, DISABLED_USERNAME, PASSWORD_HASH);
        jdbcTemplate.update("""
                INSERT INTO sys_role (id, role_name, role_code, data_scope, status)
                VALUES (?, '联调角色', 'TWD_TEST', 1, 1), (?, '联调停用角色', 'TWD_TEST_DISABLED', 1, 0)
                """, ROLE_ID, DISABLED_ROLE_ID);
        jdbcTemplate.update("""
                INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, permission_code, sort_no, visible, status)
                VALUES (?, 0, '测试目录', 1, '/twd-test', NULL, 'twd:test:dir', 1, 1, 1),
                       (?, ?, '测试菜单', 2, '/twd-test/page', 'twd/test/index', 'twd:test:view', 1, 1, 1),
                       (?, ?, '测试按钮', 3, NULL, NULL, 'twd:test:add', 1, 1, 1),
                       (?, ?, '停用菜单', 2, '/twd-test/disabled', 'twd/test/disabled', 'twd:test:disabled', 2, 1, 0),
                       (?, ?, '停用角色的菜单', 2, '/twd-test/other', 'twd/test/other', 'twd:test:other', 3, 1, 1)
                """, DIR_MENU_ID, MENU_ID, DIR_MENU_ID, BUTTON_MENU_ID, MENU_ID,
                DISABLED_MENU_ID, DIR_MENU_ID, DISABLED_ROLE_MENU_ID, DIR_MENU_ID);
        jdbcTemplate.update("""
                INSERT INTO sys_role_menu (role_id, menu_id)
                VALUES (?, ?), (?, ?), (?, ?), (?, ?), (?, ?)
                """, ROLE_ID, DIR_MENU_ID, ROLE_ID, MENU_ID, ROLE_ID, BUTTON_MENU_ID,
                ROLE_ID, DISABLED_MENU_ID, DISABLED_ROLE_ID, DISABLED_ROLE_MENU_ID);
        jdbcTemplate.update("""
                INSERT INTO sys_user_role (user_id, role_id)
                VALUES (?, ?), (?, ?)
                """, USER_ID, ROLE_ID, DISABLED_USER_ID, DISABLED_ROLE_ID);
    }

    @AfterEach
    void tearDown() {
        issuedTokenIds.forEach(loginSessionStore::remove);
        issuedTokenIds.clear();
        cleanUp();
    }

    @Test
    @DisplayName("账号密码正确时返回令牌与登录态用户，并写登录成功日志与最后登录时间")
    void loginSucceeds() throws Exception {
        int logCountBefore = countLoginLogs(USERNAME);

        ResponseEntity<String> response = login(USERNAME, PASSWORD);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode data = objectMapper.readTree(response.getBody()).get("data");
        String token = data.get("token").asText();
        assertThat(token).isNotBlank();
        assertThat(data.get("expiresIn").asLong()).isPositive();
        assertThat(data.get("user").get("username").asText()).isEqualTo(USERNAME);
        assertThat(data.get("user").get("realName").asText()).isEqualTo("联调用户");
        assertThat(data.get("user").get("admin").asBoolean()).isFalse();
        assertThat(permissionCodes(data.get("user"))).contains("twd:test:dir", "twd:test:view", "twd:test:add");
        // 停用菜单、停用角色下的菜单都不该出现在权限集合里
        assertThat(permissionCodes(data.get("user"))).doesNotContain("twd:test:disabled", "twd:test:other");
        issuedTokenIds.add(jwtTokenProvider.parse(token).tokenId());

        assertThat(countLoginLogs(USERNAME)).isEqualTo(logCountBefore + 1);
        Map<String, Object> log = latestLoginLog(USERNAME);
        assertThat(intValue(log.get("login_result"))).isEqualTo(1);
        assertThat(log.get("fail_reason")).isNull();
        assertThat(intValue(log.get("user_id"))).isEqualTo((int) USER_ID);
        assertThat((String) log.get("ip")).isNotBlank();
        assertThat((String) log.get("user_agent")).isNotBlank();

        assertThat(jdbcTemplate.queryForObject(
                "SELECT last_login_time FROM sys_user WHERE id = ?", java.sql.Timestamp.class, USER_ID)).isNotNull();
    }

    @Test
    @DisplayName("密码错误：返回统一提示语，日志记失败原因为密码错误")
    void loginFailsWithWrongPassword() throws Exception {
        ResponseEntity<String> response = login(USERNAME, "wrong-password");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(response)).isEqualTo("用户名或密码错误");
        Map<String, Object> log = latestLoginLog(USERNAME);
        assertThat(intValue(log.get("login_result"))).isEqualTo(0);
        assertThat(log.get("fail_reason")).isEqualTo("密码错误");
    }

    @Test
    @DisplayName("账号不存在：提示语与密码错误一致（不泄露账号是否存在），日志单独记原因")
    void loginFailsWithUnknownAccount() throws Exception {
        ResponseEntity<String> response = login(MISSING_USERNAME, PASSWORD);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(response)).isEqualTo("用户名或密码错误");
        Map<String, Object> log = latestLoginLog(MISSING_USERNAME);
        assertThat(intValue(log.get("login_result"))).isEqualTo(0);
        assertThat(log.get("fail_reason")).isEqualTo("账号不存在");
        assertThat(log.get("user_id")).isNull();
    }

    @Test
    @DisplayName("账号停用：即使密码正确也拒绝登录，并给出明确提示")
    void loginFailsWithDisabledAccount() throws Exception {
        ResponseEntity<String> response = login(DISABLED_USERNAME, PASSWORD);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(response)).isEqualTo("账号已停用，请联系管理员");
        assertThat(latestLoginLog(DISABLED_USERNAME).get("fail_reason")).isEqualTo("账号已停用");
    }

    @Test
    @DisplayName("账号为空时参数校验拦下请求")
    void loginRejectsBlankUsername() throws Exception {
        ResponseEntity<String> response = login("", PASSWORD);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(response)).isEqualTo("请输入账号");
    }

    @Test
    @DisplayName("当前用户接口：带令牌返回用户与权限标识，不带令牌 401")
    void currentUserRequiresToken() throws Exception {
        ResponseEntity<String> anonymous = restTemplate.getForEntity("/api/auth/me", String.class);
        assertThat(anonymous.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(objectMapper.readTree(anonymous.getBody()).get("code").asInt())
                .isEqualTo(ResultCode.UNAUTHORIZED.getCode());

        String token = loginAndGetToken(USERNAME, PASSWORD);
        ResponseEntity<String> authorized = exchange("/api/auth/me", token);
        assertThat(authorized.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode user = objectMapper.readTree(authorized.getBody()).get("data");
        assertThat(user.get("userId").asLong()).isEqualTo(USER_ID);
        assertThat(user.get("username").asText()).isEqualTo(USERNAME);
        assertThat(permissionCodes(user)).contains("twd:test:view");
    }

    @Test
    @DisplayName("菜单接口：按角色返回导航树，按钮与停用菜单不下发")
    void menusAreFilteredByRoleAndStatus() throws Exception {
        String token = loginAndGetToken(USERNAME, PASSWORD);

        ResponseEntity<String> response = exchange("/api/auth/menus", token);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode menus = objectMapper.readTree(response.getBody()).get("data");
        JsonNode directory = findById(menus, DIR_MENU_ID);
        assertThat(directory).isNotNull();
        assertThat(directory.get("menuName").asText()).isEqualTo("测试目录");
        assertThat(directory.get("children")).hasSize(1);
        assertThat(directory.get("children").get(0).get("menuName").asText()).isEqualTo("测试菜单");
        // 按钮不进导航、停用菜单不下发、别的角色（停用角色）的菜单与自己无关
        assertThat(findById(menus, BUTTON_MENU_ID)).isNull();
        assertThat(findById(menus, DISABLED_MENU_ID)).isNull();
        assertThat(findById(menus, DISABLED_ROLE_MENU_ID)).isNull();
    }

    @Test
    @DisplayName("多标签页：同一账号多次登录互不影响，退出只清当前会话")
    void logoutOnlyRemovesCurrentSession() throws Exception {
        String firstTabToken = loginAndGetToken(USERNAME, PASSWORD);
        String secondTabToken = loginAndGetToken(USERNAME, PASSWORD);

        ResponseEntity<String> logout = restTemplate.exchange("/api/auth/logout", HttpMethod.POST,
                new HttpEntity<>(null, bearerHeaders(firstTabToken)), String.class);
        assertThat(logout.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(exchange("/api/auth/me", firstTabToken).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange("/api/auth/me", secondTabToken).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("退出登录后原令牌失效；未带令牌调用退出返回 401")
    void logoutInvalidatesToken() throws Exception {
        String token = loginAndGetToken(USERNAME, PASSWORD);
        assertThat(exchange("/api/auth/me", token).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> anonymousLogout = restTemplate.postForEntity("/api/auth/logout", null, String.class);
        assertThat(anonymousLogout.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange("/api/auth/me", token).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> logout = restTemplate.exchange("/api/auth/logout", HttpMethod.POST,
                new HttpEntity<>(null, bearerHeaders(token)), String.class);
        assertThat(logout.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exchange("/api/auth/me", token).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("系统超管能拿到全部启用菜单，包含未授予普通角色的菜单")
    void adminSeesAllEnabledMenus() throws Exception {
        jdbcTemplate.update("UPDATE sys_user SET is_admin = 1 WHERE id = ?", USER_ID);
        String token = loginAndGetToken(USERNAME, PASSWORD);

        ResponseEntity<String> response = exchange("/api/auth/menus", token);

        JsonNode menus = objectMapper.readTree(response.getBody()).get("data");
        assertThat(findById(menus, DIR_MENU_ID)).isNotNull();
        assertThat(findById(menus, DISABLED_ROLE_MENU_ID)).isNotNull();
        // 停用的菜单对超管同样不下发
        assertThat(findById(menus, DISABLED_MENU_ID)).isNull();
    }

    // ------------------------------------------------------------------
    // 辅助方法
    // ------------------------------------------------------------------

    private ResponseEntity<String> login(String username, String password) {
        return restTemplate.exchange("/api/auth/login", HttpMethod.POST,
                new HttpEntity<>(Map.of("username", username, "password", password), jsonHeaders()), String.class);
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        ResponseEntity<String> response = login(username, password);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = objectMapper.readTree(response.getBody()).get("data").get("token").asText();
        issuedTokenIds.add(jwtTokenProvider.parse(token).tokenId());
        return token;
    }

    private ResponseEntity<String> exchange(String url, String token) {
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(null, bearerHeaders(token)), String.class);
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private HttpHeaders bearerHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private String messageOf(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody()).get("message").asText();
    }

    private List<String> permissionCodes(JsonNode user) {
        List<String> codes = new ArrayList<>();
        user.get("permissions").forEach(node -> codes.add(node.asText()));
        return codes;
    }

    private JsonNode findById(JsonNode nodes, long id) {
        for (JsonNode node : nodes) {
            if (node.get("id").asLong() == id) {
                return node;
            }
            JsonNode found = node.has("children") && !node.get("children").isNull()
                    ? findById(node.get("children"), id) : null;
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private int countLoginLogs(String username) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_login_log WHERE username = ?", Integer.class, username);
        return count == null ? 0 : count;
    }

    private Map<String, Object> latestLoginLog(String username) {
        return jdbcTemplate.queryForMap("""
                SELECT user_id, login_result, fail_reason, ip, user_agent
                FROM sys_login_log WHERE username = ? ORDER BY id DESC LIMIT 1
                """, username);
    }

    /** tinyint 列在不同驱动配置下可能映射成 Integer 或 Boolean，比较时统一按数值取 */
    private int intValue(Object value) {
        return value instanceof Number number ? number.intValue() : (Boolean.TRUE.equals(value) ? 1 : 0);
    }

    /** 只清理本测试自己写入的行：用户名/主键都用测试专用取值，不触碰既有数据 */
    private void cleanUp() {
        jdbcTemplate.update("DELETE FROM sys_login_log WHERE username IN (?, ?, ?)", USERNAME, DISABLED_USERNAME, MISSING_USERNAME);
        jdbcTemplate.update("DELETE FROM sys_oper_log WHERE operator_user_id IN (?, ?)", USER_ID, DISABLED_USER_ID);
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (?, ?)", USER_ID, DISABLED_USER_ID);
        jdbcTemplate.update("DELETE FROM sys_role_menu WHERE role_id IN (?, ?)", ROLE_ID, DISABLED_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (?, ?)", USER_ID, DISABLED_USER_ID);
        jdbcTemplate.update("DELETE FROM sys_role WHERE id IN (?, ?)", ROLE_ID, DISABLED_ROLE_ID);
        jdbcTemplate.update("DELETE FROM sys_menu WHERE id BETWEEN ? AND ?", DIR_MENU_ID, DISABLED_ROLE_MENU_ID);
    }
}
