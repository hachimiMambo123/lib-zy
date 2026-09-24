/**
 * 四、五、六 文档中心：分类与扩展字段、台账与文档详情、版本规则与权限规则。
 *
 * <p>相关表：{@code doc_category}、{@code doc_category_field}、{@code doc_document}、
 * {@code doc_document_ext}、{@code doc_version}、{@code doc_version_rule}、
 * {@code doc_file_object}、{@code doc_permission_rule}、{@code doc_tag}、{@code doc_document_tag}。
 *
 * <p>实现要点（详见 AGENTS.md 第 6、7 节）：文档状态 1 草稿 / 2 待审核 / 3 已发布 / 4 已作废 /
 * 5 已归档，历史资料优先归档或作废而不是删除；同一文档只能有一条 {@code is_current = 1} 的版本，
 * 发布新版本时要在同一事务内更新 {@code doc_version.is_current}、{@code doc_document.current_version_id}
 * 与 {@code latest_version_no}；版本序号靠唯一索引兜底重试，不要用 {@code max(seq)+1}；
 * 扩展字段值用 upsert；{@code doc_document.version} 是乐观锁字段。
 */
package com.twd.doccenter.module.document;
