package com.twd.doccenter.module.audit.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 文档访问日志查询条件（需求 M08-004：可按关键字、操作人与文档编号查询）。
 *
 * <p>关键字同时匹配**文档编号与文档名称**，文档编号可再单独精确收敛。
 * 线上这一页的筛选是"关键字、操作人、文档ID"，列表里显示的也是文档ID；
 * 本项目改成按文档编号（需求 M08-004 的原文就是"文档编号"，且 ID 用户无法直接得知），
 * 列表里显示"文档编号 + 文档名称"，差异记在 {@code docs/页面清单.md}。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DocAccessLogQuery extends PageQuery {

    /** 关键字：匹配文档编号或文档名称 */
    private String keyword;

    /** 文档编号，模糊匹配 */
    private String docNo;

    /** 操作人姓名，模糊匹配 */
    private String operatorName;

    /** 访问类型：1查看详情 2在线预览 3下载原件 4下载受控件 5查看历史版本 */
    private Integer accessType;

    /** 开始日期（含当天） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 结束日期（含当天） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /** 访问结果：1成功 0失败（线上没有这一项，本项目保留：失败访问同样要能查） */
    private Integer resultStatus;
}
