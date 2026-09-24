package com.twd.doccenter.security;

import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.JwtProperties;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 令牌签发与解析的单元测试，不依赖数据库与 Redis。
 */
class JwtTokenProviderTest {

    private static final String SECRET = "local-unit-test-secret-key-0123456789abcdef";

    private JwtProperties jwtProperties;
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        jwtProperties = new JwtProperties();
        jwtProperties.setSecret(SECRET);
        jwtProperties.setIssuer("doc-center-test");
        jwtProperties.setExpireMinutes(30L);
        jwtTokenProvider = new JwtTokenProvider(jwtProperties);
    }

    @Test
    @DisplayName("签发的令牌能解析出用户身份与令牌标识")
    void issueAndParse() {
        JwtTokenProvider.IssuedToken issuedToken = jwtTokenProvider.issue(loginUser(7L, "zhangsan"));

        JwtTokenProvider.ParsedToken parsedToken = jwtTokenProvider.parse(issuedToken.token());

        assertThat(parsedToken.tokenId()).isEqualTo(issuedToken.tokenId());
        assertThat(parsedToken.userId()).isEqualTo(7L);
        assertThat(parsedToken.username()).isEqualTo("zhangsan");
        assertThat(issuedToken.token()).isNotBlank();
        assertThat(issuedToken.ttl()).isBetween(Duration.ofMinutes(29), Duration.ofMinutes(30));
    }

    @Test
    @DisplayName("两次签发得到不同的令牌标识")
    void tokenIdIsUnique() {
        String first = jwtTokenProvider.issue(loginUser(7L, "zhangsan")).tokenId();
        String second = jwtTokenProvider.issue(loginUser(7L, "zhangsan")).tokenId();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("过期令牌解析失败，按未登录处理")
    void parseExpiredToken() {
        String expiredToken = Jwts.builder()
                .id("expired-token-id")
                .issuer(jwtProperties.getIssuer())
                .subject("7")
                .claim("uid", 7L)
                .claim("username", "zhangsan")
                .issuedAt(Date.from(Instant.now().minus(Duration.ofHours(2))))
                .expiration(Date.from(Instant.now().minus(Duration.ofHours(1))))
                .signWith(signingKey(), Jwts.SIG.HS256)
                .compact();

        assertThatThrownBy(() -> jwtTokenProvider.parse(expiredToken))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getCode()).isEqualTo(ResultCode.UNAUTHORIZED.getCode());
                    assertThat(ex.getMessage()).contains("过期");
                });
    }

    @Test
    @DisplayName("签名被篡改的令牌解析失败")
    void parseTamperedToken() {
        String token = jwtTokenProvider.issue(loginUser(7L, "zhangsan")).token();
        // 固定改签名段的第一个字符：base64url 每 4 个字符表示 3 字节，末位字符带无效低位，
        // 只改末位有可能解出同一段签名（校验照样通过），会让本用例偶发失败。
        int signatureStart = token.lastIndexOf('.') + 1;
        char firstChar = token.charAt(signatureStart);
        String tamperedToken = token.substring(0, signatureStart)
                + (firstChar == 'a' ? "b" : "a")
                + token.substring(signatureStart + 1);

        assertThatThrownBy(() -> jwtTokenProvider.parse(tamperedToken))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.UNAUTHORIZED.getCode()));
    }

    @Test
    @DisplayName("签发方不一致的令牌解析失败")
    void parseTokenFromAnotherIssuer() {
        JwtProperties otherProperties = new JwtProperties();
        otherProperties.setSecret(SECRET);
        otherProperties.setIssuer("another-app");
        otherProperties.setExpireMinutes(30L);
        String tokenFromAnotherIssuer = new JwtTokenProvider(otherProperties)
                .issue(loginUser(7L, "zhangsan"))
                .token();

        assertThatThrownBy(() -> jwtTokenProvider.parse(tokenFromAnotherIssuer))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(ResultCode.UNAUTHORIZED.getCode()));
    }

    private LoginUser loginUser(Long userId, String username) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(userId);
        loginUser.setUsername(username);
        loginUser.setRealName(username);
        loginUser.setPermissions(Set.of("doc:read"));
        return loginUser;
    }

    private javax.crypto.SecretKey signingKey() {
        return Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }
}
