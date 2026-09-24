package com.twd.doccenter.module.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 个人中心的本地环境测试：资料查询与维护、修改密码、修改密码后的会话失效。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380），默认跳过：
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
class ProfileApiTest {

    /** 明文 123456 的 BCrypt 密文 */
    private static final String PASSWORD_HASH = "$2a$10$WOW7k7XHEw7WFqsQ6Lprg.W42QvbRFLA26xOEKLpDbxngzy.hVkOW";
    private static final String PASSWORD = "123456";
    private static final String NEW_PASSWORD = "twdNew123";

    private static final long USER_ID = 9003L;
    private static final String USERNAME = "twd_profile_user";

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
                INSERT INTO sys_user (id, username, password, real_name, mobile, email, dept_id, job_title, status, is_admin)
                VALUES (?, ?, ?, '联调用户', '13800000002', 'twd_profile@example.com', 1, '工程师', 1, 0)
                """, USER_ID, USERNAME, PASSWORD_HASH);
    }

    @AfterEach
    void tearDown() {
        issuedTokenIds.forEach(loginSessionStore::remove);
        issuedTokenIds.clear();
        cleanUp();
    }

    @Test
    @DisplayName("查看本人资料只返回个人中心字段")
    void getProfileReturnsOwnProfile() throws Exception {
        String token = loginAndGetToken(PASSWORD);

        ResponseEntity<String> response = exchange(HttpMethod.GET, "/api/profile", token, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode profile = objectMapper.readTree(response.getBody()).get("data");
        assertThat(profile.get("username").asText()).isEqualTo(USERNAME);
        assertThat(profile.get("realName").asText()).isEqualTo("联调用户");
        assertThat(profile.get("mobile").asText()).isEqualTo("13800000002");
        assertThat(profile.get("email").asText()).isEqualTo("twd_profile@example.com");
        assertThat(profile.get("jobTitle").asText()).isEqualTo("工程师");
        // 响应里不能出现密码、状态、超管标记
        assertThat(profile.has("password")).isFalse();
        assertThat(profile.has("status")).isFalse();
        assertThat(profile.has("isAdmin")).isFalse();
    }

    @Test
    @DisplayName("维护资料：落库成功、响应返回新值、会话里的姓名同步刷新")
    void updateProfilePersistsAndRefreshesSession() throws Exception {
        String token = loginAndGetToken(PASSWORD);
        Map<String, Object> body = Map.of(
                "realName", "李四",
                "mobile", "13900000001",
                "email", "lisi@example.com",
                "jobTitle", "高级工程师");

        ResponseEntity<String> response = exchange(HttpMethod.PUT, "/api/profile", token, body);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode profile = objectMapper.readTree(response.getBody()).get("data");
        assertThat(profile.get("realName").asText()).isEqualTo("李四");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT real_name, mobile, email, job_title FROM sys_user WHERE id = ?", USER_ID);
        assertThat(row.get("real_name")).isEqualTo("李四");
        assertThat(row.get("mobile")).isEqualTo("13900000001");
        assertThat(row.get("email")).isEqualTo("lisi@example.com");
        assertThat(row.get("job_title")).isEqualTo("高级工程师");

        // 顶部用户区取自会话，改完资料要能立刻看到新姓名
        ResponseEntity<String> me = exchange(HttpMethod.GET, "/api/auth/me", token, null);
        assertThat(objectMapper.readTree(me.getBody()).get("data").get("realName").asText()).isEqualTo("李四");

        assertThat(latestOperLog("UPDATE_PROFILE")).isEqualTo(1);
    }

    @Test
    @DisplayName("资料校验：手机号格式错误与姓名为空都被挡下，且不落库")
    void updateProfileValidatesInput() throws Exception {
        String token = loginAndGetToken(PASSWORD);

        ResponseEntity<String> badMobile = exchange(HttpMethod.PUT, "/api/profile", token,
                Map.of("realName", "李四", "mobile", "12345"));
        assertThat(badMobile.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(badMobile)).isEqualTo("手机号格式不正确");

        Map<String, Object> blankName = new HashMap<>();
        blankName.put("realName", "");
        blankName.put("mobile", "13900000001");
        ResponseEntity<String> blankRealName = exchange(HttpMethod.PUT, "/api/profile", token, blankName);
        assertThat(blankRealName.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(blankRealName)).isEqualTo("请输入姓名");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT real_name, mobile FROM sys_user WHERE id = ?", USER_ID);
        assertThat(row.get("real_name")).isEqualTo("联调用户");
        assertThat(row.get("mobile")).isEqualTo("13800000002");
    }

    @Test
    @DisplayName("修改密码：旧密码不正确时拒绝，原密码依然可用")
    void changePasswordRejectsWrongOldPassword() throws Exception {
        String token = loginAndGetToken(PASSWORD);

        ResponseEntity<String> response = exchange(HttpMethod.PUT, "/api/profile/password", token,
                passwordBody("wrong-old", NEW_PASSWORD, NEW_PASSWORD));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(response)).isEqualTo("旧密码不正确");
        assertThat(latestOperLog("CHANGE_PASSWORD")).isEqualTo(0);
        // 原密码没被动过，当前会话也还在
        assertThat(exchange(HttpMethod.GET, "/api/auth/me", token, null).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(loginAndGetToken(PASSWORD)).isNotBlank();
    }

    @Test
    @DisplayName("修改密码：两次输入不一致、新旧密码相同都被挡下")
    void changePasswordValidatesConsistency() throws Exception {
        String token = loginAndGetToken(PASSWORD);

        ResponseEntity<String> mismatched = exchange(HttpMethod.PUT, "/api/profile/password", token,
                passwordBody(PASSWORD, NEW_PASSWORD, "twdNew456"));
        assertThat(mismatched.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(mismatched)).isEqualTo("两次输入的新密码不一致");

        ResponseEntity<String> sameAsOld = exchange(HttpMethod.PUT, "/api/profile/password", token,
                passwordBody(PASSWORD, PASSWORD, PASSWORD));
        assertThat(sameAsOld.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(sameAsOld)).isEqualTo("新密码不能与旧密码相同");

        // 新密码长度不足 6 位由参数校验拦下
        ResponseEntity<String> tooShort = exchange(HttpMethod.PUT, "/api/profile/password", token,
                passwordBody(PASSWORD, "123", "123"));
        assertThat(tooShort.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(messageOf(tooShort)).isEqualTo("新密码长度需为 6-32 个字符");
    }

    @Test
    @DisplayName("修改密码成功后全部会话失效，必须用新密码重新登录")
    void changePasswordInvalidatesAllSessions() throws Exception {
        String firstSession = loginAndGetToken(PASSWORD);
        String secondSession = loginAndGetToken(PASSWORD);

        ResponseEntity<String> response = exchange(HttpMethod.PUT, "/api/profile/password", firstSession,
                passwordBody(PASSWORD, NEW_PASSWORD, NEW_PASSWORD));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        // 两个会话都被踢下线：包括发起修改的那个
        assertThat(exchange(HttpMethod.GET, "/api/auth/me", firstSession, null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange(HttpMethod.GET, "/api/auth/me", secondSession, null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(login(PASSWORD).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ResponseEntity<String> newLogin = login(NEW_PASSWORD);
        assertThat(newLogin.getStatusCode()).isEqualTo(HttpStatus.OK);
        String newToken = objectMapper.readTree(newLogin.getBody()).get("data").get("token").asText();
        issuedTokenIds.add(jwtTokenProvider.parse(newToken).tokenId());
        assertThat(exchange(HttpMethod.GET, "/api/auth/me", newToken, null).getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(latestOperLog("CHANGE_PASSWORD")).isEqualTo(1);
    }

    @Test
    @DisplayName("操作日志不落请求体，避免密码写进日志表")
    void operLogNeverStoresRequestPayload() throws Exception {
        String token = loginAndGetToken(PASSWORD);
        exchange(HttpMethod.PUT, "/api/profile/password", token, passwordBody(PASSWORD, NEW_PASSWORD, NEW_PASSWORD));

        Map<String, Object> log = jdbcTemplate.queryForMap("""
                SELECT module_name, biz_type, request_uri, request_method, request_param, response_data, operation_result
                FROM sys_oper_log WHERE operator_user_id = ? ORDER BY id DESC LIMIT 1
                """, USER_ID);
        assertThat(log.get("module_name")).isEqualTo("AUTH");
        assertThat(log.get("biz_type")).isEqualTo("CHANGE_PASSWORD");
        assertThat(log.get("request_uri")).isEqualTo("/api/profile/password");
        assertThat(log.get("request_method")).isEqualTo("PUT");
        assertThat(log.get("request_param")).isNull();
        assertThat(log.get("response_data")).isNull();
    }

    // ------------------------------------------------------------------
    // 辅助方法
    // ------------------------------------------------------------------

    private Map<String, Object> passwordBody(String oldPassword, String newPassword, String confirmPassword) {
        Map<String, Object> body = new HashMap<>();
        body.put("oldPassword", oldPassword);
        body.put("newPassword", newPassword);
        body.put("confirmPassword", confirmPassword);
        return body;
    }

    private ResponseEntity<String> login(String password) {
        return restTemplate.exchange("/api/auth/login", HttpMethod.POST,
                new HttpEntity<>(Map.of("username", USERNAME, "password", password), jsonHeaders()), String.class);
    }

    private String loginAndGetToken(String password) throws Exception {
        ResponseEntity<String> response = login(password);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = objectMapper.readTree(response.getBody()).get("data").get("token").asText();
        issuedTokenIds.add(jwtTokenProvider.parse(token).tokenId());
        return token;
    }

    private ResponseEntity<String> exchange(HttpMethod method, String url, String token, Object body) {
        HttpHeaders headers = token == null ? jsonHeaders() : bearerHeaders(token);
        return restTemplate.exchange(url, method, new HttpEntity<>(body, headers), String.class);
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private HttpHeaders bearerHeaders(String token) {
        HttpHeaders headers = jsonHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private String messageOf(ResponseEntity<String> response) throws Exception {
        return objectMapper.readTree(response.getBody()).get("message").asText();
    }

    /** 最近一条指定业务类型的操作日志结果（1 成功 0 失败），没有则返回 -1 */
    private int latestOperLog(String bizType) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT operation_result FROM sys_oper_log
                WHERE operator_user_id = ? AND biz_type = ? ORDER BY id DESC LIMIT 1
                """, USER_ID, bizType);
        if (rows.isEmpty()) {
            return -1;
        }
        Object value = rows.get(0).get("operation_result");
        return value instanceof Number number ? number.intValue() : (Boolean.TRUE.equals(value) ? 1 : 0);
    }

    /** 只清理本测试自己写入的行 */
    private void cleanUp() {
        jdbcTemplate.update("DELETE FROM sys_login_log WHERE username = ?", USERNAME);
        jdbcTemplate.update("DELETE FROM sys_oper_log WHERE operator_user_id = ?", USER_ID);
        jdbcTemplate.update("DELETE FROM sys_user WHERE id = ?", USER_ID);
    }
}
