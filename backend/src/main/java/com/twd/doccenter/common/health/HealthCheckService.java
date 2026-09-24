package com.twd.doccenter.common.health;

import com.twd.doccenter.config.properties.MinioProperties;
import io.minio.BucketExistsArgs;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 依赖连通性检查：数据库、Redis、对象存储各自探测一次，任何一个失败都只记录原因、不抛异常，
 * 保证自检接口本身永远可用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthCheckService {

    private static final String UP = "UP";
    private static final String DOWN = "DOWN";

    private final Environment environment;
    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate stringRedisTemplate;
    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    public HealthVo check() {
        Map<String, String> dependencies = new LinkedHashMap<>();
        dependencies.put("mysql", checkMysql());
        dependencies.put("redis", checkRedis());
        dependencies.put("minio", checkMinio());

        HealthVo healthVo = new HealthVo();
        healthVo.setApplication(environment.getProperty("spring.application.name", "doc-center"));
        healthVo.setActiveProfiles(List.of(environment.getActiveProfiles()));
        healthVo.setServerTime(LocalDateTime.now());
        healthVo.setDependencies(dependencies);
        return healthVo;
    }

    private String checkMysql() {
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return UP;
        } catch (Exception ex) {
            log.warn("连通性自检失败：数据库不可用，原因={}", ex.getMessage());
            return DOWN;
        }
    }

    private String checkRedis() {
        try {
            String pong = stringRedisTemplate.execute((RedisCallback<String>) connection -> connection.ping());
            return "PONG".equalsIgnoreCase(pong) ? UP : DOWN;
        } catch (Exception ex) {
            log.warn("连通性自检失败：Redis 不可用，原因={}", ex.getMessage());
            return DOWN;
        }
    }

    private String checkMinio() {
        String bucket = minioProperties.getBucket();
        try {
            if (minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                return UP;
            }
            log.warn("连通性自检失败：对象存储桶不存在 bucket={}", bucket);
            return DOWN;
        } catch (Exception ex) {
            log.warn("连通性自检失败：对象存储不可用，原因={}", ex.getMessage());
            return DOWN;
        }
    }
}
