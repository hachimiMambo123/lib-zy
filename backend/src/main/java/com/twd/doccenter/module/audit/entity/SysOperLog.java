package com.twd.doccenter.module.audit.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统操作日志（{@code sys_oper_log}）。
 *
 * <p>只插入、不更新不删除。{@code request_param} / {@code response_data} 两列刻意不写入：
 * 请求体里可能带密码等敏感内容，宁可少记也不落库（AGENTS.md 第 7 节"不向前端暴露底层请求细节"，
 * 且第 11 节要求敏感配置与凭据不得落库）。
 */
@Data
@TableName("sys_oper_log")
public class SysOperLog {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属模块名称，如 DOCUMENT、SYSTEM、WORKFLOW */
    private String moduleName;

    /** 业务类型，如 INSERT、UPDATE、DELETE、PUBLISH、DOWNLOAD、APPROVE */
    private String bizType;

    /** 业务对象ID */
    private Long bizId;

    /** 操作人ID */
    private Long operatorUserId;

    /** 操作人姓名 */
    private String operatorName;

    /** 请求URI */
    private String requestUri;

    /** HTTP请求方法 */
    private String requestMethod;

    /** 操作结果：1成功 0失败 */
    private Integer operationResult;

    /** 错误信息 */
    private String errorMsg;

    /** 客户端IP地址 */
    private String ip;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;
}
