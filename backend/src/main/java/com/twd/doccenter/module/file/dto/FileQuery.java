package com.twd.doccenter.module.file.dto;

import lombok.Data;

/**
 * 文件查询条件（需求 M09-002：根据文件编号、文档或版本查询文件详情）。
 *
 * <p>按文件编号查走 {@code GET /api/files/{id}}，本对象只服务于"按文档或版本查"：
 * 两个条件至少给一个，都不给时报参数错误——否则等于把整库的版本文件捞出来。
 */
@Data
public class FileQuery {

    /** 文档ID */
    private Long documentId;

    /** 版本ID */
    private Long versionId;
}
