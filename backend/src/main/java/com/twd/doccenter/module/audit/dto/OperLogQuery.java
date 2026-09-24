package com.twd.doccenter.module.audit.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 操作日志查询条件（需求 M08-002、M08-003：按模块名称、业务类型、操作人、操作结果与时间范围查询）。
 *
 * <p>模块名称与业务类型在这两个字段里存的是**码值**（`SYSTEM`、`DOCUMENT_INSERT` 这类），
 * 页面上用下拉选，取值就是列表里显示的那几种中文，前端提交对应的码值。
 * 操作人按**姓名**模糊匹配（线上筛的是"操作人ID"，本项目按姓名更便于使用）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OperLogQuery extends PageQuery {

    /** 模块名称码值：AUTH / SYSTEM / DOCUMENT / FILE / WORKFLOW */
    private String moduleName;

    /** 业务类型码值，如 DOCUMENT_INSERT、VERSION_UPLOAD、APPROVAL_SUBMIT */
    private String bizType;

    /** 业务对象ID，精确匹配（排障时按业务ID收敛） */
    private Long bizId;

    /** 操作人姓名，模糊匹配 */
    private String operatorName;

    /** 操作结果：1成功 0失败 */
    private Integer operationResult;

    /** 开始日期（含当天） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginDate;

    /** 结束日期（含当天） */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
