/**
 * 二、首页工作台：关键指标卡片、文件类型分布、近 7 日趋势、操作类型分布。
 *
 * <p>只读聚合，不写入任何表。统计口径按登录用户的数据范围过滤（{@code sys_role.data_scope}），
 * 数据来源：{@code doc_document}、{@code doc_version}、{@code doc_file_object}、
 * {@code doc_access_log}、{@code sys_oper_log}、{@code wf_approval_task}。
 *
 * <p>指标与图表口径以线上系统实际展示为准（AGENTS.md 硬规则 R1）。
 */
package com.twd.doccenter.module.dashboard;
