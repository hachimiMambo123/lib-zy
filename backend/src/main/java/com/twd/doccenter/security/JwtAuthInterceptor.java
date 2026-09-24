package com.twd.doccenter.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 认证与鉴权拦截器。
 *
 * <p>处理顺序：放行清单 → 令牌解析 → Redis 会话校验 → {@link RequiresPermission} 权限校验。
 * 前两步失败返回 401，权限不足返回 403，响应体与全局异常处理保持同一格式。
 *
 * <p>放行清单只服务于免登录接口（运维自检、开放接口）；业务接口一律要带令牌，
 * 不做"按路径前缀整体放行"的例外。
 */
@Slf4j
@Component
public class JwtAuthInterceptor implements HandlerInterceptor {

    private final JwtTokenProvider jwtTokenProvider;
    private final LoginSessionStore loginSessionStore;
    private final BearerTokenResolver bearerTokenResolver;
    private final SecurityProperties securityProperties;
    private final ObjectMapper objectMapper;
    private final List<PathPattern> permitPatterns;

    public JwtAuthInterceptor(JwtTokenProvider jwtTokenProvider,
                              LoginSessionStore loginSessionStore,
                              BearerTokenResolver bearerTokenResolver,
                              SecurityProperties securityProperties,
                              ObjectMapper objectMapper) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.loginSessionStore = loginSessionStore;
        this.bearerTokenResolver = bearerTokenResolver;
        this.securityProperties = securityProperties;
        this.objectMapper = objectMapper;
        this.permitPatterns = securityProperties.getPermitUrls().stream()
                .map(PathPatternParser.defaultInstance::parse)
                .toList();
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        // 跨域预检请求不带令牌，直接放行
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        // 静态资源等非控制器请求不在这里处理
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        if (isPermittedPath(request)) {
            return true;
        }

        String token = bearerTokenResolver.resolve(request);
        if (token == null) {
            return writeError(response, ResultCode.UNAUTHORIZED);
        }

        LoginUser loginUser;
        try {
            JwtTokenProvider.ParsedToken parsedToken = jwtTokenProvider.parse(token);
            // 会话被删除（退出登录、账号停用、权限调整强制下线）即视为令牌失效
            loginUser = loginSessionStore.get(parsedToken.tokenId());
        } catch (BizException ex) {
            return writeError(response, ResultCode.UNAUTHORIZED, ex.getMessage());
        }
        if (loginUser == null) {
            log.debug("会话不存在或已失效 uri={}", request.getRequestURI());
            return writeError(response, ResultCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }

        RequiresPermission requiresPermission = handlerMethod.getMethodAnnotation(RequiresPermission.class);
        if (requiresPermission != null && !loginUser.isAdmin() && !hasAnyPermission(loginUser, requiresPermission)) {
            log.warn("越权访问被拦截 userId={} permission={} uri={}",
                    loginUser.getUserId(), String.join("|", requiresPermission.value()), request.getRequestURI());
            return writeError(response, ResultCode.FORBIDDEN);
        }

        LoginUserContext.set(loginUser);
        return true;
    }

    /**
     * 注解上标了多个权限标识时任一命中即通过（见 {@link RequiresPermission}）。
     *
     * <p>标空数组属于配置错误，按"不通过"处理，避免漏校验。
     */
    private boolean hasAnyPermission(LoginUser loginUser, RequiresPermission requiresPermission) {
        for (String permission : requiresPermission.value()) {
            if (loginUser.getPermissions().contains(permission)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        LoginUserContext.clear();
    }

    private boolean isPermittedPath(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        PathContainer pathContainer = PathContainer.parsePath(path);
        return permitPatterns.stream().anyMatch(pattern -> pattern.matches(pathContainer));
    }

    private boolean writeError(HttpServletResponse response, ResultCode resultCode) throws IOException {
        return writeError(response, resultCode, resultCode.getMessage());
    }

    private boolean writeError(HttpServletResponse response, ResultCode resultCode, String message) throws IOException {
        response.setStatus(resultCode.getCode());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.error(resultCode.getCode(), message)));
        return false;
    }
}
