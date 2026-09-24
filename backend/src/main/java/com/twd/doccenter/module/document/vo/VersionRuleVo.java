package com.twd.doccenter.module.document.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 版本规则列表行（对应线上「版本规则」列表列：规则名称、规则编码、规则类型、格式模式、初始版本、
 * 流水号长度、日期格式、手工输入、主版本递增、次版本递增、排序、状态、描述）。
 *
 * <p>三个开关按线上的文案展示为「允许 / 禁止」，不是「是 / 否」。
 */
@Data
public class VersionRuleVo {

    /** 规则ID */
    private Long id;

    /** 规则名称 */
    private String ruleName;

    /** 规则编码 */
    private String ruleCode;

    /** 规则类型：1字母递增 2主版本递增 3主次版本递增 4日期+流水 5手工输入正则校验 6自定义扩展预留 */
    private Integer ruleType;

    /** 格式模式 */
    private String formatPattern;

    /** 版本号校验正则 */
    private String regexPattern;

    /** 初始版本号 */
    private String initialVersion;

    /** 流水号位数 */
    private Integer seqLength;

    /** 日期格式 */
    private String datePattern;

    /** 是否允许手工输入：1允许 0禁止 */
    private Integer allowManualInput;

    /** 是否支持主版本升级：1允许 0禁止 */
    private Integer allowMajorIncrement;

    /** 是否支持次版本升级：1允许 0禁止 */
    private Integer allowMinorIncrement;

    /** 排序号 */
    private Integer sortNo;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 描述 */
    private String description;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
