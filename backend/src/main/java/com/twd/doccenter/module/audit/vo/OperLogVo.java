package com.twd.doccenter.module.audit.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志一行（需求 M08-002、M08-003）。
 *
 * <p>列对照线上操作日志页：日志ID、模块名称、业务类型、业务ID、操作人、结果、错误信息、
 * 客户端IP、操作时间。模块名称与业务类型下发**码值**，由前端按字典翻成中文
 * （线上展示的是"系统管理""修改用户状态"这类中文，库里存的同样是码值）。
 *
 * <p><b>刻意不下发请求 URI 与请求方法。</b>AGENTS.md 第 7 节与需求 M08 的业务规则都要求
 * "不向前端暴露底层请求细节"：这两列在库里照常写入（排障时可直接查库），但不出现在接口与页面上
 * （线上把这两列摆在列表里，本项目按规则不展示，差异记在 {@code docs/页面清单.md}）。
 */
@Data
public class OperLogVo {

    /** 日志ID */
    private Long id;

    /** 模块名称码值：AUTH / SYSTEM / DOCUMENT / FILE / WORKFLOW */
    private String moduleName;

    /** 业务类型码值，如 DOCUMENT_INSERT、VERSION_UPLOAD、APPROVAL_SUBMIT */
    private String bizType;

    /** 业务对象ID */
    private Long bizId;

    /** 操作人ID */
    private Long operatorUserId;

    /** 操作人姓名 */
    private String operatorName;

    /** 操作结果：1成功 0失败 */
    private Integer operationResult;

    /** 错误信息（失败时的原因） */
    private String errorMsg;

    /** 客户端IP */
    private String ip;

    /** 操作时间 */
    private LocalDateTime createdAt;
}
