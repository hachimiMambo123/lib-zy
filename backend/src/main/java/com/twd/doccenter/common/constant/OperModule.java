package com.twd.doccenter.common.constant;

/**
 * 操作日志的模块名取值：{@code sys_oper_log.module_name}（AGENTS.md 第 6 节）。
 *
 * <p>与业务类型 {@code biz_type} 搭配使用，取值集中在这里，避免各模块写出
 * "SYSTEM" / "System" / "system" 三种写法导致日志按模块查不全。
 */
public final class OperModule {

    /** 登录认证与个人中心 */
    public static final String AUTH = "AUTH";

    /** 系统管理（用户、部门、菜单、角色、系统配置） */
    public static final String SYSTEM = "SYSTEM";

    /** 文件服务（通用上传、预览与下载链接） */
    public static final String FILE = "FILE";

    /** 文档中心（分类与扩展字段、台账与文档详情、版本规则与权限规则） */
    public static final String DOCUMENT = "DOCUMENT";

    /** 审批流程（提交审核、审批通过、审批驳回） */
    public static final String WORKFLOW = "WORKFLOW";

    private OperModule() {
    }
}
