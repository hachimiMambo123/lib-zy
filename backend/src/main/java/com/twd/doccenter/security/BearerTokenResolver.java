package com.twd.doccenter.security;

import com.twd.doccenter.config.properties.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * 从请求头解析访问令牌。
 *
 * <p>请求头名称与前缀取 {@code app.security.token-header} / {@code token-prefix} 配置，
 * 拦截器与退出登录接口共用同一份规则，避免两处写法不一致导致"能登录不能退出"。
 */
@Component
@RequiredArgsConstructor
public class BearerTokenResolver {

    private final SecurityProperties securityProperties;

    /** 解析令牌；请求头缺失或为空时返回 null */
    public String resolve(HttpServletRequest request) {
        String header = request.getHeader(securityProperties.getTokenHeader());
        if (header == null || header.isBlank()) {
            return null;
        }
        String prefix = securityProperties.getTokenPrefix();
        if (prefix != null && !prefix.isEmpty() && header.startsWith(prefix)) {
            String token = header.substring(prefix.length()).trim();
            return token.isEmpty() ? null : token;
        }
        String token = header.trim();
        return token.isEmpty() ? null : token;
    }

    /** Authorization 请求头名，写接口文档与排查问题时用 */
    public String headerName() {
        return securityProperties.getTokenHeader() == null ? HttpHeaders.AUTHORIZATION
                : securityProperties.getTokenHeader();
    }
}
