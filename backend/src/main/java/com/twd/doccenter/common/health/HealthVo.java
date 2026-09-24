package com.twd.doccenter.common.health;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 连通性自检结果。只暴露"通/不通"，不带连接串、版本号等内部信息。
 */
@Data
public class HealthVo {

    private String application;

    private List<String> activeProfiles;

    private LocalDateTime serverTime;

    /** 依赖组件状态：mysql、redis、minio，取值 UP / DOWN */
    private Map<String, String> dependencies;
}
