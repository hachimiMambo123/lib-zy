package com.twd.doccenter.config;

import com.twd.doccenter.security.JwtAuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 层配置：注册认证与鉴权拦截器。
 *
 * <p>不做 CORS 配置：开发期前端由 Vite 代理转发 {@code /api}，生产由 Nginx 同源转发静态资源与
 * {@code /api}，前后端不跨域。
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final JwtAuthInterceptor jwtAuthInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtAuthInterceptor)
                .addPathPatterns("/api/**", "/open/api/**");
    }
}
