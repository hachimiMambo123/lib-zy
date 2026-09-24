package com.twd.doccenter.security;

import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 令牌的签发与解析。
 *
 * <p>令牌只承载身份标识（jti、用户 ID、登录账号），不放权限明细：权限放 Redis 会话里，
 * 这样角色权限调整、账号停用后可以直接删会话让旧令牌立刻失效，不必等令牌自然过期。
 *
 * <p>解析失败统一抛 401 业务异常，调用方不需要认识 jjwt 的异常类型。
 */
@Component
public class JwtTokenProvider {

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_USERNAME = "username";

    private final JwtProperties jwtProperties;
    private final SecretKey signingKey;

    public JwtTokenProvider(JwtProperties jwtProperties) {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("app.jwt.secret 未配置，无法初始化 JWT 签发组件");
        }
        this.jwtProperties = jwtProperties;
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** 签发令牌 */
    public IssuedToken issue(LoginUser loginUser) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(Duration.ofMinutes(jwtProperties.getExpireMinutes()));
        String tokenId = UUID.randomUUID().toString().replace("-", "");

        String token = Jwts.builder()
                .id(tokenId)
                .issuer(jwtProperties.getIssuer())
                .subject(String.valueOf(loginUser.getUserId()))
                .claim(CLAIM_USER_ID, loginUser.getUserId())
                .claim(CLAIM_USERNAME, loginUser.getUsername())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        return new IssuedToken(token, tokenId, Duration.between(issuedAt, expiresAt));
    }

    /** 解析并校验令牌；过期、签名不符、签发方不符都按未登录处理 */
    public ParsedToken parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(jwtProperties.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Number userId = claims.get(CLAIM_USER_ID, Number.class);
            if (userId == null || claims.getId() == null) {
                throw new BizException(ResultCode.UNAUTHORIZED, "登录凭证不完整，请重新登录");
            }
            return new ParsedToken(
                    claims.getId(),
                    userId.longValue(),
                    claims.get(CLAIM_USERNAME, String.class),
                    claims.getExpiration() == null ? null : claims.getExpiration().toInstant());
        } catch (ExpiredJwtException ex) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录状态已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录凭证无效，请重新登录");
        }
    }

    /** 签发结果：令牌串、令牌唯一标识（会话 key）、有效期 */
    public record IssuedToken(String token, String tokenId, Duration ttl) {
    }

    /** 解析结果 */
    public record ParsedToken(String tokenId, Long userId, String username, Instant expiresAt) {
    }
}
