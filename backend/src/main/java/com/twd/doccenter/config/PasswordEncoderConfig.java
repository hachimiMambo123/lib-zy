package com.twd.doccenter.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码存储配置。
 *
 * <p>密码只存密文：{@code sys_user.password} 存 BCrypt 哈希（自带随机盐，同一密码每次哈希都不同），
 * 校验用 {@link PasswordEncoder#matches}。明文密码不落库、不写日志、不进响应体。
 *
 * <p>只引入 {@code spring-security-crypto} 这一个加密工具包，不用 Spring Security 的过滤器链——
 * 本项目的认证与鉴权由 {@code JwtAuthInterceptor} 承担，不引入范围外的框架（AGENTS.md 第 11 节）。
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
