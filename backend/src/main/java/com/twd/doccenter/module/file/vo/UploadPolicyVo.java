package com.twd.doccenter.module.file.vo;

import lombok.Data;

import java.util.List;

/**
 * 上传约束（前端上传组件用：文件选择框的 accept 与大小提示）。
 *
 * <p>取值来自 {@code sys_config}：{@code doc.maxUploadSizeMb} 与 {@code doc.allowedFileExt}。
 * 前端拿到后只是为了"选文件时就能提示"，真正的校验在服务端——绕过前端直接调上传接口
 * 同样会被拒（AGENTS.md 第 7 节）。
 */
@Data
public class UploadPolicyVo {

    /** 单文件最大上传大小（MB） */
    private Long maxUploadSizeMb;

    /** 允许上传的文件后缀（小写、不带点） */
    private List<String> allowedFileExt;
}
