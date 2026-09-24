package com.twd.doccenter.module.audit.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统登录日志（{@code sys_login_log}）。
 *
 * <p>日志类表只插入、不更新不删除（AGENTS.md 第 6 节）。登录成功与失败都要写：
 * 失败时 {@code user_id} 允许为空（账号不存在时无从关联），{@code fail_reason} 记录原因。
 */
@Data
@TableName("sys_login_log")
public class SysLoginLog {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID，登录失败且账号不存在时为空 */
    private Long userId;

    /** 登录账号 */
    private String username;

    /** 客户端IP地址 */
    private String ip;

    /** 客户端User-Agent */
    private String userAgent;

    /** 登录结果：1成功 0失败 */
    private Integer loginResult;

    /** 失败原因 */
    private String failReason;

    /** 创建时间（数据库默认值维护），即登录时间 */
    private LocalDateTime createdAt;
}
