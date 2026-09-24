/**
 * 八、日志审计：登录日志、操作日志、文档访问日志、文档变更日志、变更前后对比。
 *
 * <p>相关表：{@code sys_login_log}、{@code sys_oper_log}、{@code doc_access_log}、
 * {@code doc_change_log}。
 *
 * <p>实现要点：日志表只插入，不更新不删除；本模块只提供查询。展示上不暴露底层请求细节，
 * 敏感配置值不明文展示。写入动作由产生行为的模块负责：登录写 {@code sys_login_log}，
 * 关键写操作写 {@code sys_oper_log}，文档访问写 {@code doc_access_log}，
 * 生命周期变化写 {@code doc_change_log}（含变更前后快照）。
 */
package com.twd.doccenter.module.audit;
