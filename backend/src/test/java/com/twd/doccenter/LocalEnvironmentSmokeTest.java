package com.twd.doccenter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.config.properties.MinioProperties;
import com.twd.doccenter.security.JwtTokenProvider;
import com.twd.doccenter.security.LoginSessionStore;
import com.twd.doccenter.security.LoginUser;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import io.minio.BucketExistsArgs;
import io.minio.MinioClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 本地环境冒烟测试：验证配置接线是否真的通——数据库、Redis、对象存储、统一响应体、
 * 认证鉴权拦截器。
 *
 * <p>需要本地依赖在运行（MySQL 3307 / Redis 6380 / MinIO 9000），所以默认跳过，
 * 显式带上环境变量再跑：
 *
 * <pre>
 * cd backend
 * TWD_LOCAL_ENV=true mvn test
 * </pre>
 *
 * <p>依赖没起时 {@code mvn test} 仍然全绿（本类被跳过），不影响日常构建。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TWD_LOCAL_ENV", matches = "true")
@Import(LocalEnvironmentSmokeTest.ProtectedProbeController.class)
class LocalEnvironmentSmokeTest {

    private static final String PROBE_URL = "/api/test-probe/protected";

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private MinioProperties minioProperties;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private LoginSessionStore loginSessionStore;

    private final List<String> issuedTokenIds = new ArrayList<>();

    @AfterEach
    void cleanUpSessions() {
        issuedTokenIds.forEach(loginSessionStore::remove);
        issuedTokenIds.clear();
    }

    @Test
    @DisplayName("数据库可连通，doc_center 结构与 doc_center.sql 一致（35 张表）")
    void databaseIsReachable() {
        assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()", Integer.class);
        assertThat(tableCount).isEqualTo(35);
    }

    @Test
    @DisplayName("Redis 可连通（6380 带密码）")
    void redisIsReachable() {
        String pong = stringRedisTemplate.execute((RedisCallback<String>) connection -> connection.ping());
        assertThat(pong).isEqualToIgnoringCase("PONG");
    }

    @Test
    @DisplayName("对象存储可连通，桶已由启动逻辑创建")
    void minioIsReachable() throws Exception {
        boolean bucketExists = minioClient.bucketExists(
                BucketExistsArgs.builder().bucket(minioProperties.getBucket()).build());
        assertThat(bucketExists).isTrue();
    }

    @Test
    @DisplayName("自检接口返回统一响应体，且三项依赖均为 UP")
    void healthEndpointReportsDependenciesUp() throws Exception {
        ResponseEntity<String> response = restTemplate.getForEntity("/api/health", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.get("code").asInt()).isEqualTo(ResultCode.SUCCESS.getCode());
        assertThat(body.get("message").asText()).isEqualTo(ResultCode.SUCCESS.getMessage());

        JsonNode dependencies = body.get("data").get("dependencies");
        assertThat(dependencies.get("mysql").asText()).isEqualTo("UP");
        assertThat(dependencies.get("redis").asText()).isEqualTo("UP");
        assertThat(dependencies.get("minio").asText()).isEqualTo("UP");
    }

    @Test
    @DisplayName("不带令牌访问受保护接口返回 401 与统一响应体")
    void protectedEndpointWithoutToken() throws Exception {
        ResponseEntity<String> response = restTemplate.getForEntity(PROBE_URL, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.get("code").asInt()).isEqualTo(ResultCode.UNAUTHORIZED.getCode());
    }

    @Test
    @DisplayName("令牌解析通过但会话已删除（强制下线）仍返回 401")
    void protectedEndpointWithRevokedSession() throws Exception {
        String token = issueTokenAndSaveSession("tester", false, "test:read");
        jwtTokenProvider.parse(token); // 令牌本身合法
        loginSessionStore.remove(jwtTokenProvider.parse(token).tokenId());

        ResponseEntity<String> response = restTemplate.exchange(PROBE_URL, HttpMethod.GET,
                new HttpEntity<>(bearerHeaders(token)), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("携带有效会话且有权限时接口可访问")
    void protectedEndpointWithPermission() throws Exception {
        String token = issueTokenAndSaveSession("tester", false, "test:read");

        ResponseEntity<String> response = restTemplate.exchange(PROBE_URL, HttpMethod.GET,
                new HttpEntity<>(bearerHeaders(token)), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.get("data").asText()).isEqualTo("ok:tester");
    }

    @Test
    @DisplayName("已登录但缺少权限标识返回 403")
    void protectedEndpointWithoutPermission() throws Exception {
        String token = issueTokenAndSaveSession("tester", false, "doc:read");

        ResponseEntity<String> response = restTemplate.exchange(PROBE_URL, HttpMethod.GET,
                new HttpEntity<>(bearerHeaders(token)), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.get("code").asInt()).isEqualTo(ResultCode.FORBIDDEN.getCode());
    }

    @Test
    @DisplayName("系统超管跳过权限标识校验")
    void adminBypassesPermissionCheck() throws Exception {
        String token = issueTokenAndSaveSession("admin", true);

        ResponseEntity<String> response = restTemplate.exchange(PROBE_URL, HttpMethod.GET,
                new HttpEntity<>(bearerHeaders(token)), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(objectMapper.readTree(response.getBody()).get("data").asText()).isEqualTo("ok:admin");
    }

    @Test
    @DisplayName("不存在的接口返回统一格式的 404，而不是默认错误页")
    void unknownEndpointReturnsUnifiedBody() throws Exception {
        ResponseEntity<String> response = restTemplate.getForEntity("/api/not-exists", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.get("code").asInt()).isEqualTo(ResultCode.NOT_FOUND.getCode());
        assertThat(body.get("message").asText()).isEqualTo(ResultCode.NOT_FOUND.getMessage());
    }

    private String issueTokenAndSaveSession(String username, boolean admin, String... permissions) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(1L);
        loginUser.setUsername(username);
        loginUser.setRealName(username);
        loginUser.setAdmin(admin);
        loginUser.setPermissions(Set.of(permissions));

        JwtTokenProvider.IssuedToken issuedToken = jwtTokenProvider.issue(loginUser);
        loginSessionStore.save(issuedToken.tokenId(), loginUser, issuedToken.ttl());
        issuedTokenIds.add(issuedToken.tokenId());
        return issuedToken.token();
    }

    private HttpHeaders bearerHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    /**
     * 测试用探针接口：验证 {@code @RequiresPermission} 与服务端权限校验是否真的生效。
     * 只存在于测试代码里，不进入主程序。
     */
    @RestController
    @RequestMapping("/api/test-probe")
    static class ProtectedProbeController {

        @GetMapping("/protected")
        @RequiresPermission("test:read")
        public ApiResponse<String> protectedEndpoint() {
            return ApiResponse.success("ok:" + LoginUserContext.require().getUsername());
        }
    }
}
