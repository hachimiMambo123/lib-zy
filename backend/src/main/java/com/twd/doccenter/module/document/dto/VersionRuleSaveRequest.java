package com.twd.doccenter.module.document.dto;

import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.VersionRuleType;
import com.twd.doccenter.common.constant.YesNo;
import com.twd.doccenter.module.document.entity.DocVersionRule;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增 / 编辑版本规则（需求 M06-001）。
 *
 * <p>字段与线上「新增版本规则」抽屉一一对应：规则名称、规则编码、规则类型、格式模式、正则表达式、
 * 初始版本、流水号长度、日期格式、允许手工输入、主版本递增、次版本递增、排序号、状态、描述、备注。
 */
@Data
public class VersionRuleSaveRequest {

    /** 规则名称 */
    @NotBlank(message = "请输入规则名称")
    @Size(max = 128, message = "规则名称不能超过 128 个字符")
    private String ruleName;

    /** 规则编码，系统内唯一 */
    @NotBlank(message = "请输入规则编码")
    @Size(max = 64, message = "规则编码不能超过 64 个字符")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "规则编码只能包含字母、数字与下划线")
    private String ruleCode;

    /** 规则类型：1字母递增 2主版本递增 3主次版本递增 4日期+流水 5手工输入正则校验 6自定义扩展预留 */
    @NotNull(message = "请选择规则类型")
    @Min(value = VersionRuleType.ALPHA, message = "规则类型不正确")
    @Max(value = VersionRuleType.CUSTOM, message = "规则类型不正确")
    private Integer ruleType;

    /** 格式模式，说明性配置（如 {ALPHA}、{MAJOR}.{MINOR}、{DATE}-{SEQ}） */
    @Size(max = 128, message = "格式模式不能超过 128 个字符")
    private String formatPattern;

    /** 版本号校验正则，手工输入时使用 */
    @Size(max = 255, message = "正则表达式不能超过 255 个字符")
    private String regexPattern;

    /** 初始版本号（无历史版本时使用），如 A、1.0 */
    @Size(max = 64, message = "初始版本不能超过 64 个字符")
    private String initialVersion;

    /** 流水号位数（日期+流水规则使用，默认 3） */
    @Min(value = 0, message = "流水号长度不能小于 0")
    @Max(value = 10, message = "流水号长度不能超过 10")
    private Integer seqLength;

    /** 日期格式（日期+流水规则使用），如 yyyyMMdd */
    @Size(max = 32, message = "日期格式不能超过 32 个字符")
    private String datePattern;

    /** 是否允许手工输入：1允许 0不允许，不传按不允许 */
    private Integer allowManualInput;

    /** 是否支持主版本升级：1支持 0不支持 */
    private Integer allowMajorIncrement;

    /** 是否支持次版本升级：1支持 0不支持 */
    private Integer allowMinorIncrement;

    /** 排序号，越小越靠前 */
    private Integer sortNo;

    /** 状态：1启用 0停用，不传按启用 */
    private Integer status;

    /** 规则说明 */
    @Size(max = 500, message = "描述不能超过 500 个字符")
    private String description;

    /** 备注 */
    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;

    /** 组装实体（不含主键与人/时间字段，由 service 补齐） */
    public DocVersionRule toEntity() {
        DocVersionRule rule = new DocVersionRule();
        rule.setRuleName(ruleName.trim());
        rule.setRuleCode(ruleCode.trim());
        rule.setRuleType(ruleType);
        rule.setFormatPattern(trimToNull(formatPattern));
        rule.setRegexPattern(trimToNull(regexPattern));
        rule.setInitialVersion(trimToNull(initialVersion));
        rule.setSeqLength(seqLength == null ? 0 : seqLength);
        rule.setDatePattern(trimToNull(datePattern));
        rule.setAllowManualInput(flagOrDefault(allowManualInput));
        rule.setAllowMajorIncrement(flagOrDefault(allowMajorIncrement));
        rule.setAllowMinorIncrement(flagOrDefault(allowMinorIncrement));
        rule.setSortNo(sortNo == null ? 0 : sortNo);
        rule.setStatus(status == null ? EnableStatus.ENABLED : status);
        rule.setDescription(trimToNull(description));
        rule.setRemark(trimToNull(remark));
        return rule;
    }

    private Integer flagOrDefault(Integer flag) {
        return flag == null ? YesNo.NO : flag;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
