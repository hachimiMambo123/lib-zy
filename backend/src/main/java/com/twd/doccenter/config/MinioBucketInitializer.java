package com.twd.doccenter.config;

import com.twd.doccenter.config.properties.MinioProperties;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 启动时确保对象存储桶存在。
 *
 * <p>设计取舍：对象存储连不上不阻断应用启动（否则本机没起 MinIO 就连页面都打不开），
 * 只记 WARN；真正用到文件的上传/预览接口会在各自的失败路径上给出明确提示。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MinioBucketInitializer implements ApplicationRunner {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    @Override
    public void run(ApplicationArguments args) {
        String bucket = minioProperties.getBucket();
        try {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (exists) {
                log.info("对象存储桶已存在 bucket={}", bucket);
                return;
            }
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            log.info("对象存储桶不存在，已自动创建 bucket={}", bucket);
        } catch (Exception ex) {
            log.warn("对象存储不可用，文件上传与预览将在调用时失败：bucket={} 原因={}", bucket, ex.getMessage());
        }
    }
}
