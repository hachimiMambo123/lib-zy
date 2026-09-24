/**
 * 九、文件服务：通用上传、文件查询、预览与下载链接、在线预览。
 *
 * <p>相关表：{@code doc_file_object}加上对象存储（MinIO）。
 *
 * <p>实现要点：{@code object_key} 全局唯一且必须含 UUID，禁止用可重复的业务名拼路径；
 * 上传成功后回填 {@code doc_version.file_id}（预览件回填 {@code preview_file_id}）并维护
 * {@code file_upload_status} 与 {@code file_upload_error}；上传大小上限读 {@code sys_config}；
 * 预览与下载用短有效期预签名 URL，能否预览/下载以权限判定为准。
 */
package com.twd.doccenter.module.file;
