package com.twd.doccenter.module.audit.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 登录日志查询条件（需求 M08-001）。
 *
 * <p>筛选项对照线上登录日志页：登录账号、客户端 IP、登录结果、开始/结束日期。
 * 线上还有一项"用户ID"文本筛选，本项目不提供——用户看的是账号，ID 要先去用户管理里查，
 * 对定位问题没有帮助（差异记在 {@code docs/页面清单.md}）。
 *
 * <p>时间范围按**日期**收：开始日期当天的 00:00:00 起、结束日期当天的 23:59:59 止，
 * 由 service 补全时分秒，页面上只需要选日期。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class LoginLogQuery extends PageQuery {

    /** 登录账号，模糊匹配 */
    private String username;

    /** 客户端 IP，模糊匹配 */
    private String ip;

    /** 登录结果：1成功 0失败 */
    private Integer loginResult;

    /** 开始日期（含当天） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 结束日期（含当天） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
