package com.twd.doccenter.module.system.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.module.system.dto.ConfigQuery;
import com.twd.doccenter.module.system.dto.ConfigSaveRequest;
import com.twd.doccenter.module.system.service.ConfigService;
import com.twd.doccenter.module.system.vo.ConfigVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统配置接口（需求 M03-020 ~ M03-022）。
 *
 * <p>权限标识与线上按钮一致：查看 {@code system:config:view}、新增 {@code system:config:add}、
 * 编辑 {@code system:config:edit}、删除 {@code system:config:delete}。
 * 配置没有独立的启停接口，状态在编辑里改（与线上一致）。
 */
@RestController
@RequestMapping("/api/system/configs")
@RequiredArgsConstructor
public class ConfigController {

    private final ConfigService configService;

    /** 分页查询配置 */
    @GetMapping
    @RequiresPermission("system:config:view")
    public ApiResponse<PageResult<ConfigVo>> page(@Valid ConfigQuery query) {
        return ApiResponse.success(configService.page(query));
    }

    /** 配置详情 */
    @GetMapping("/{id}")
    @RequiresPermission("system:config:view")
    public ApiResponse<ConfigVo> detail(@PathVariable Long id) {
        return ApiResponse.success(configService.detail(id));
    }

    /** 新增配置 */
    @PostMapping
    @RequiresPermission("system:config:add")
    public ApiResponse<Long> create(@Valid @RequestBody ConfigSaveRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(configService.create(request, LoginUserContext.require(), httpRequest));
    }

    /** 编辑配置（含启停状态） */
    @PutMapping("/{id}")
    @RequiresPermission("system:config:edit")
    public ApiResponse<Void> update(@PathVariable Long id, @Valid @RequestBody ConfigSaveRequest request,
                                    HttpServletRequest httpRequest) {
        configService.update(id, request, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }

    /** 删除配置 */
    @DeleteMapping("/{id}")
    @RequiresPermission("system:config:delete")
    public ApiResponse<Void> delete(@PathVariable Long id, HttpServletRequest httpRequest) {
        configService.delete(id, LoginUserContext.require(), httpRequest);
        return ApiResponse.success();
    }
}
