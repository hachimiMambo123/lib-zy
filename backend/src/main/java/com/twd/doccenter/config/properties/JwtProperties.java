package com.twd.doccenter.config.properties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT 配置。
 *
 * <p>{@code secret} 属于敏感配置（AGENTS.md 第 11 节），只写在 {@code application-local.yml}，
 * 不入仓库、不入库注释、日志里也不打印。缺失或过短会在启动时直接失败，避免带着弱密钥上线。
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    /** 签名密钥，HS256 要求至少 32 字节 */
    @NotBlank(message = "app.jwt.secret 未配置，请在 application-local.yml 中设置")
    @Size(min = 32, message = "app.jwt.secret 长度不足 32 字节，HS256 签名要求至少 32 字节")
    private String secret;

    /** 签发方标识，解析时校验 */
    @NotBlank
    private String issuer = "doc-center";

    /** 令牌有效期（分钟） */
    @Min(value = 1, message = "app.jwt.expire-minutes 必须大于 0")
    private long expireMinutes = 120L;
}
