package com.twd.doccenter.common.health;

import com.twd.doccenter.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 连通性自检接口，用于本地冒烟验证与部署后的存活探测。
 *
 * <p>不属于第 2 节的业务模块，不进菜单、不参与权限体系：它只回答"服务起来了没有、
 * 依赖连得上没有"，返回内容里没有任何业务数据。
 */
@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private final HealthCheckService healthCheckService;

    @GetMapping
    public ApiResponse<HealthVo> health() {
        return ApiResponse.success(healthCheckService.check());
    }
}
