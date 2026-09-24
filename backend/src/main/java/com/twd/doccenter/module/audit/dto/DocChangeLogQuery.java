package com.twd.doccenter.module.audit.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 文档变更日志查询条件（需求 M08-005、M08-006：按文档编号、版本编号、变更类型、操作人与时间范围查询）。
 *
 * <p>变更类型是下拉（取值见 {@code ChangeType} 字典），线上这一项是文本输入——要按码值输入
 * 才查得到，页面上显示的却是中文，本项目改成下拉直接选（差异记在 {@code docs/页面清单.md}）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DocChangeLogQuery extends PageQuery {

    /** 文档编号，模糊匹配 */
    private String docNo;

    /** 版本号，模糊匹配 */
    private String versionNo;

    /** 变更类型码值，如 CREATE_DOC、UPLOAD_VERSION、PUBLISH */
    private String changeType;

    /** 操作人姓名，模糊匹配 */
    private String operatorName;

    /** 开始日期（含当天） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 结束日期（含当天） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
