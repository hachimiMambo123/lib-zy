package com.twd.doccenter.config.properties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * MinIO 对象存储配置。AK/SK 属于敏感配置，只写在 {@code application-local.yml}。
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.minio")
public class MinioProperties {

    /** 服务地址，如 http://127.0.0.1:9000 */
    @NotBlank(message = "app.minio.endpoint 未配置")
    private String endpoint;

    @NotBlank(message = "app.minio.access-key 未配置")
    private String accessKey;

    @NotBlank(message = "app.minio.secret-key 未配置")
    private String secretKey;

    /** 存放文档文件的桶，应用启动时若不存在则自动创建 */
    @NotBlank(message = "app.minio.bucket 未配置")
    private String bucket;

    /** 预览与下载预签名链接的有效期（分钟），按"短有效期"原则设置 */
    @Min(value = 1, message = "app.minio.presign-expire-minutes 必须大于 0")
    private int presignExpireMinutes = 30;
}
