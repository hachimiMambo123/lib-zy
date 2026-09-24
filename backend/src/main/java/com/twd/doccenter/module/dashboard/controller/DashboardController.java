package com.twd.doccenter.module.dashboard.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.dashboard.service.DashboardService;
import com.twd.doccenter.module.dashboard.vo.DashboardVo;
import com.twd.doccenter.security.LoginUserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 首页工作台接口（需求 M02-001 ~ M02-004）。
 *
 * <p>**只要求登录，不要求权限标识**：首页是登录后的默认落地页（路由 {@code /home} 是框架级页面，
 * 不在菜单树里），任何能登录的账号都要能看到它。数据本身按**文档可见性**裁剪
 * （部门数据范围 + 访问策略 + 权限规则），对应需求 M02 的业务规则
 * "指标与图表数据随角色数据范围展示；无权限用户仅见其可见范围"——
 * 看不见文档的账号，看到的就是它可见范围内的那些数字。
 */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    /** 首页全部数据（四个指标卡片 + 三个图表一次返回） */
    @GetMapping
    public ApiResponse<DashboardVo> dashboard() {
        return ApiResponse.success(dashboardService.dashboard(LoginUserContext.require()));
    }
}
