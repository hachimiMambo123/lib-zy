package com.twd.doccenter.module.audit.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.module.audit.dto.DocAccessLogQuery;
import com.twd.doccenter.module.audit.dto.DocChangeLogQuery;
import com.twd.doccenter.module.audit.dto.LoginLogQuery;
import com.twd.doccenter.module.audit.dto.OperLogQuery;
import com.twd.doccenter.module.audit.service.AuditLogQueryService;
import com.twd.doccenter.module.audit.vo.DocAccessLogVo;
import com.twd.doccenter.module.audit.vo.DocChangeLogVo;
import com.twd.doccenter.module.audit.vo.LoginLogVo;
import com.twd.doccenter.module.audit.vo.OperLogVo;
import com.twd.doccenter.security.LoginUserContext;
import com.twd.doccenter.security.RequiresPermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 日志审计接口（需求 M08-001 ~ M08-006）。
 *
 * <p>四类日志四个接口，权限标识与线上「日志审计」菜单一致：
 * 登录日志 {@code log:login:view}、操作日志 {@code log:oper:view}、
 * 文档访问日志 {@code log:docAccess:view}、文档变更日志 {@code log:docChange:view}。
 *
 * <p><b>只有查询，没有增删改</b>：日志由各业务模块在动作发生时写入
 * （{@code LoginLogService} / {@code OperLogService} / {@code DocAccessLogService} /
 * {@code DocChangeLogService}），本模块只读——日志表按设计只插入不更新不删除
 * （AGENTS.md 第 11 节）。
 *
 * <p>文档访问日志与文档变更日志在 service 里还会按文档可见性过滤（部门数据范围 +
 * 访问策略 + 权限规则），看不见的文档其日志也不可见。
 */
@RestController
@RequestMapping("/api/log")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogQueryService auditLogQueryService;

    /** 登录日志分页（登录账号、客户端IP、登录结果、时间范围） */
    @GetMapping("/login-logs")
    @RequiresPermission("log:login:view")
    public ApiResponse<PageResult<LoginLogVo>> loginLogs(@Valid LoginLogQuery query) {
        return ApiResponse.success(auditLogQueryService.loginLogPage(query));
    }

    /** 操作日志分页（模块、业务类型、业务ID、操作人、操作结果、时间范围） */
    @GetMapping("/oper-logs")
    @RequiresPermission("log:oper:view")
    public ApiResponse<PageResult<OperLogVo>> operLogs(@Valid OperLogQuery query) {
        return ApiResponse.success(auditLogQueryService.operLogPage(query));
    }

    /** 文档访问日志分页（关键字、文档编号、操作人、访问类型、访问结果、时间范围） */
    @GetMapping("/doc-access-logs")
    @RequiresPermission("log:docAccess:view")
    public ApiResponse<PageResult<DocAccessLogVo>> docAccessLogs(@Valid DocAccessLogQuery query) {
        return ApiResponse.success(auditLogQueryService.accessLogPage(query, LoginUserContext.require()));
    }

    /** 文档变更日志分页（文档编号、版本号、变更类型、操作人、时间范围） */
    @GetMapping("/doc-change-logs")
    @RequiresPermission("log:docChange:view")
    public ApiResponse<PageResult<DocChangeLogVo>> docChangeLogs(@Valid DocChangeLogQuery query) {
        return ApiResponse.success(auditLogQueryService.changeLogPage(query, LoginUserContext.require()));
    }
}
