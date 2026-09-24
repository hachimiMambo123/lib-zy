package com.twd.doccenter.module.document.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档版本号规则（{@code doc_version_rule}）。
 *
 * <p>规则的五个可用类型与线上「版本规则」页里的现成规则一一对应（详细取值见
 * {@code scripts/init-local-data.sql}）：
 * <ol>
 *   <li><b>字母递增</b>：格式 {@code {ALPHA}}、初始版本 A —— A、B、…、Z、AA、AB、AZ、BA…；</li>
 *   <li><b>主版本递增</b>：格式 {@code {MAJOR}.0}、初始版本 1.0 —— 1.0、2.0、3.0；</li>
 *   <li><b>主次版本递增</b>：格式 {@code {MAJOR}.{MINOR}}、初始版本 1.0 —— 1.0、1.1、…、2.0；</li>
 *   <li><b>日期+流水</b>：格式 {@code {DATE}-{SEQ}}、日期格式 yyyyMMdd、流水 3 位 —— 20260423-001；</li>
 *   <li><b>手工输入（正则校验）</b>：由上传者填写版本号，按 {@code regex_pattern} 校验。</li>
 * </ol>
 * 第六类「自定义扩展预留」在字典里占位，本期不实现（配了它会在生成版本号时明确报错）。
 */
@Data
@TableName("doc_version_rule")
public class DocVersionRule {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 规则名称 */
    private String ruleName;

    /** 规则编码，系统内唯一 */
    private String ruleCode;

    /** 规则类型：1字母递增 2主版本递增 3主次版本递增 4日期+流水 5手工输入正则校验 6自定义扩展预留 */
    private Integer ruleType;

    /** 格式模式，如 {ALPHA}、{MAJOR}.{MINOR}、{DATE}-{SEQ} */
    private String formatPattern;

    /** 版本号校验正则，手工输入时使用 */
    private String regexPattern;

    /** 初始版本号，如 A、1.0 */
    private String initialVersion;

    /** 流水号位数，日期流水等规则可用 */
    private Integer seqLength;

    /** 日期格式，如 yyyyMMdd */
    private String datePattern;

    /** 是否允许手工输入：1允许 0不允许 */
    private Integer allowManualInput;

    /** 是否支持主版本升级：1支持 0不支持 */
    private Integer allowMajorIncrement;

    /** 是否支持次版本升级：1支持 0不支持 */
    private Integer allowMinorIncrement;

    /** 规则说明 */
    private String description;

    /** 排序号，越小越靠前 */
    private Integer sortNo;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建人ID */
    private Long createdBy;

    /** 创建时间（数据库默认值维护） */
    private LocalDateTime createdAt;

    /** 更新人ID */
    private Long updatedBy;

    /** 更新时间（数据库 ON UPDATE 维护） */
    private LocalDateTime updatedAt;
}
