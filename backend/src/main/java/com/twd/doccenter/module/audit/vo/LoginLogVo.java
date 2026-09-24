package com.twd.doccenter.module.audit.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录日志一行（需求 M08-001）。
 *
 * <p>列对照线上登录日志页：日志ID、用户ID、登录账号、登录结果、失败原因、客户端IP、
 * 客户端、登录时间。其中「客户端」是服务端从 User-Agent 解析出的"浏览器 / 操作系统"
 * （如 {@code Chrome / Windows}），原始 User-Agent 一并带出用于悬停查看。
 */
@Data
public class LoginLogVo {

    /** 日志ID */
    private Long id;

    /** 用户ID（登录失败且账号不存在时为空） */
    private Long userId;

    /** 登录账号 */
    private String username;

    /** 登录结果：1成功 0失败 */
    private Integer loginResult;

    /** 失败原因 */
    private String failReason;

    /** 客户端IP */
    private String ip;

    /** 客户端（浏览器 / 操作系统），解析不出来时为空 */
    private String clientText;

    /** 原始 User-Agent */
    private String userAgent;

    /** 登录时间 */
    private LocalDateTime createdAt;
}
