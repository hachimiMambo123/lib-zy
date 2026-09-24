/**
 * 十、开放接口（对外查询）：开放分类树、组合查询文档、结果过滤与调用约束。
 *
 * <p>统一前缀 {@code /open/api/**}，免登录放行（见 {@code app.security.permit-urls}）。
 *
 * <p>实现要点：只返回未删除、状态为已发布（{@code doc_document.status = 3}）且当前版本原文件
 * {@code file_upload_status = 2} 的文档；分页每页有上限（默认 100、硬上限 200）；
 * 返回临时预览/下载链接；不判断文档访问策略、不校验调用方身份，靠网络访问控制限定范围——
 * 不要擅自加鉴权破坏调用方约定。
 */
package com.twd.doccenter.module.open;
