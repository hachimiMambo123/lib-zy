package com.twd.doccenter.module.document.service;

import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.VersionRuleType;
import com.twd.doccenter.common.constant.YesNo;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.document.entity.DocVersionRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 版本号生成的单元测试（需求 M06-001）。
 *
 * <p>口径取自线上「版本规则」页里那五条现成规则：字母递增 A→B→…→Z→AA→AB→AZ→BA、
 * 主版本递增 1.0→2.0、主次版本递增 1.0→1.1（可升主版本）、日期+流水 20260423-001、
 * 手工输入按正则校验。不依赖 Spring 与数据库。
 */
class VersionNumberGeneratorTest {

    private final VersionNumberGenerator generator = new VersionNumberGenerator();

    private static final LocalDate REFERENCE_DATE = LocalDate.of(2026, 4, 23);

    /* ------------------------------ 字母递增 ------------------------------ */

    @Test
    @DisplayName("字母递增：无历史用初始版本，之后逐位进位到 Z、AA、AZ、BA")
    void alphaIncrement() {
        DocVersionRule rule = alphaRule();
        assertThat(generator.generate(rule, List.of(), null, false, REFERENCE_DATE)).isEqualTo("A");
        assertThat(generator.generate(rule, List.of("A"), null, false, REFERENCE_DATE)).isEqualTo("B");
        assertThat(generator.generate(rule, List.of("A", "B", "C"), null, false, REFERENCE_DATE)).isEqualTo("D");
        assertThat(generator.generate(rule, List.of("Z"), null, false, REFERENCE_DATE)).isEqualTo("AA");
        assertThat(generator.generate(rule, List.of("A", "Z", "AA"), null, false, REFERENCE_DATE)).isEqualTo("AB");
        assertThat(generator.generate(rule, List.of("AZ"), null, false, REFERENCE_DATE)).isEqualTo("BA");
        // 小写也认，且不区分大小写地取最大值（aa = 27，下一个是 28 = AB）
        assertThat(generator.generate(rule, List.of("aa", "b"), null, false, REFERENCE_DATE)).isEqualTo("AB");
    }

    @Test
    @DisplayName("字母递增：解析不了的版本号被跳过，不影响生成")
    void alphaSkipsUnparsable() {
        DocVersionRule rule = alphaRule();
        assertThat(generator.generate(rule, List.of("V1", "临时版", "B"), null, false, REFERENCE_DATE))
                .isEqualTo("C");
    }

    /* --------------------------- 主版本 / 主次版本 --------------------------- */

    @Test
    @DisplayName("主版本递增：1.0 → 2.0 → 3.0")
    void majorIncrement() {
        DocVersionRule rule = numericRule(VersionRuleType.MAJOR, 1, 0);
        assertThat(generator.generate(rule, List.of(), null, false, REFERENCE_DATE)).isEqualTo("1.0");
        assertThat(generator.generate(rule, List.of("1.0"), null, false, REFERENCE_DATE)).isEqualTo("2.0");
        assertThat(generator.generate(rule, List.of("1.0", "2.0"), null, false, REFERENCE_DATE)).isEqualTo("3.0");
    }

    @Test
    @DisplayName("主次版本递增：默认升次版本，允许时才能升主版本")
    void majorMinorIncrement() {
        DocVersionRule rule = numericRule(VersionRuleType.MAJOR_MINOR, 1, 1);
        assertThat(generator.generate(rule, List.of(), null, false, REFERENCE_DATE)).isEqualTo("1.0");
        assertThat(generator.generate(rule, List.of("1.0"), null, false, REFERENCE_DATE)).isEqualTo("1.1");
        assertThat(generator.generate(rule, List.of("1.1", "1.2"), null, false, REFERENCE_DATE)).isEqualTo("1.3");
        assertThat(generator.generate(rule, List.of("1.3"), null, true, REFERENCE_DATE)).isEqualTo("2.0");
    }

    @Test
    @DisplayName("主次版本递增：规则没开主版本升级时要求升主版本会被拒绝")
    void majorBumpRejectedWhenNotAllowed() {
        DocVersionRule rule = numericRule(VersionRuleType.MAJOR_MINOR, 0, 1);
        assertThatThrownBy(() -> generator.generate(rule, List.of("1.0"), null, true, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不支持主版本升级");
    }

    @Test
    @DisplayName("主次版本递增：规则没开次版本递增时只能升主版本")
    void minorBumpRejectedWhenNotAllowed() {
        DocVersionRule rule = numericRule(VersionRuleType.MAJOR_MINOR, 1, 0);
        assertThatThrownBy(() -> generator.generate(rule, List.of("1.0"), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不支持次版本递增");
        assertThat(generator.generate(rule, List.of("1.0"), null, true, REFERENCE_DATE)).isEqualTo("2.0");
    }

    /* ----------------------------- 日期 + 流水 ----------------------------- */

    @Test
    @DisplayName("日期流水：当天从 001 起，同日递增，隔天回到 001")
    void dateSeqIncrement() {
        DocVersionRule rule = dateSeqRule("yyyyMMdd", 3);
        assertThat(generator.generate(rule, List.of(), null, false, REFERENCE_DATE)).isEqualTo("20260423-001");
        assertThat(generator.generate(rule, List.of("20260423-001"), null, false, REFERENCE_DATE))
                .isEqualTo("20260423-002");
        assertThat(generator.generate(rule, List.of("20260423-001", "20260423-005", "20260422-009"), null, false,
                REFERENCE_DATE)).isEqualTo("20260423-006");
        assertThat(generator.generate(rule, List.of("20260423-003"), null, false, REFERENCE_DATE.plusDays(1)))
                .isEqualTo("20260424-001");
    }

    @Test
    @DisplayName("日期流水：支持自定义日期格式与流水位数")
    void dateSeqCustomFormat() {
        DocVersionRule rule = dateSeqRule("yyyy-MM-dd", 2);
        assertThat(generator.generate(rule, List.of(), null, false, REFERENCE_DATE)).isEqualTo("2026-04-23-01");
        assertThat(generator.generate(rule, List.of("2026-04-23-01"), null, false, REFERENCE_DATE))
                .isEqualTo("2026-04-23-02");
    }

    @Test
    @DisplayName("日期流水：当天流水超出位数时明确报错，不生成越长的编号")
    void dateSeqOverflow() {
        DocVersionRule rule = dateSeqRule("yyyyMMdd", 2);
        assertThatThrownBy(() -> generator.generate(rule, List.of("20260423-99"), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("超出");
    }

    /* ------------------------------ 手工输入 ------------------------------ */

    @Test
    @DisplayName("手工输入：手工类型的规则必须给版本号，且按正则校验")
    void manualInput() {
        DocVersionRule rule = manualRule("^[A-Za-z0-9._-]{1,64}$");
        assertThatThrownBy(() -> generator.generate(rule, List.of(), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("要求手工输入");
        assertThat(generator.generate(rule, List.of(), "2026-A", true, REFERENCE_DATE)).isEqualTo("2026-A");
        assertThatThrownBy(() -> generator.generate(rule, List.of(), "版本 带空格", false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("版本号格式不正确");
    }

    @Test
    @DisplayName("手工输入：自动类型的规则没开允许手工输入时拒绝手工值，开了就用手工值")
    void manualInputNeedsPermission() {
        DocVersionRule autoRule = alphaRule();
        autoRule.setAllowManualInput(YesNo.NO);
        assertThatThrownBy(() -> generator.generate(autoRule, List.of(), "自定义版", false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不允许手工输入");

        DocVersionRule manualAllowed = alphaRule();
        manualAllowed.setAllowManualInput(YesNo.YES);
        assertThat(generator.generate(manualAllowed, List.of("A"), "自定义版", false, REFERENCE_DATE))
                .isEqualTo("自定义版");
        // 没给手工值就按规则自动生成
        assertThat(generator.generate(manualAllowed, List.of("A"), null, false, REFERENCE_DATE)).isEqualTo("B");
    }

    /* ------------------------------ 其他分支 ------------------------------ */

    @Test
    @DisplayName("自定义扩展预留类型：明确报不支持，不退化成别的规则")
    void customTypeNotSupported() {
        DocVersionRule rule = alphaRule();
        rule.setRuleType(VersionRuleType.CUSTOM);
        assertThatThrownBy(() -> generator.generate(rule, List.of(), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("尚未支持");
    }

    @Test
    @DisplayName("规则或初始版本不合法时给出可读原因")
    void invalidConfigurations() {
        assertThatThrownBy(() -> generator.generate(null, List.of(), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("未找到可用的版本号规则");

        DocVersionRule badAlpha = alphaRule();
        badAlpha.setInitialVersion("1");
        assertThatThrownBy(() -> generator.generate(badAlpha, List.of(), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("不是合法的字母序号");

        DocVersionRule badNumeric = numericRule(VersionRuleType.MAJOR, 1, 0);
        badNumeric.setInitialVersion("A");
        assertThatThrownBy(() -> generator.generate(badNumeric, List.of(), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("初始版本号不正确");

        DocVersionRule badType = alphaRule();
        badType.setRuleType(99);
        assertThatThrownBy(() -> generator.generate(badType, List.of(), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("版本规则类型不正确");
    }

    @Test
    @DisplayName("数字型规则允许把初始版本写成 1，统一补成 1.0")
    void numericInitialNormalized() {
        DocVersionRule rule = numericRule(VersionRuleType.MAJOR, 1, 0);
        rule.setInitialVersion("2");
        assertThat(generator.generate(rule, List.of(), null, false, REFERENCE_DATE)).isEqualTo("2.0");
    }

    @Test
    @DisplayName("日期格式校验：能编译但取不到时区的模式要被拒绝；不填按默认格式")
    void datePatternValidation() {
        // yyyy-YYYY-zz 能通过 ofPattern，但格式化时取不到时区——不在配置阶段拦下就会变成 500
        assertThatThrownBy(() -> generator.validateDatePattern("yyyy-YYYY-zz"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("日期格式不正确");
        assertThatThrownBy(() -> generator.validateDatePattern("yyyy-MM-dd'"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("日期格式不正确");

        // 合法的模式不报错；不填（null / 空串 / 只有空格）按"没配置日期格式"处理
        generator.validateDatePattern("yyyyMMdd");
        generator.validateDatePattern("yyyy-MM-dd");
        generator.validateDatePattern(null);
        generator.validateDatePattern("");
        generator.validateDatePattern("   ");

        // 规则里没配日期格式时，生成时回退到默认的 yyyyMMdd
        DocVersionRule withoutPattern = dateSeqRule(null, 3);
        assertThat(generator.generate(withoutPattern, List.of(), null, false, REFERENCE_DATE))
                .isEqualTo("20260423-001");

        // 规则里配了一个取不到时区的格式（历史脏数据）：生成时报可读错误，不是 500
        DocVersionRule badPattern = dateSeqRule("yyyy-YYYY-zz", 3);
        assertThatThrownBy(() -> generator.generate(badPattern, List.of(), null, false, REFERENCE_DATE))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("日期格式不正确");
    }

    /* ------------------------------- 规则样例 ------------------------------- */

    private DocVersionRule alphaRule() {
        DocVersionRule rule = baseRule(VersionRuleType.ALPHA, "字母递增版本");
        rule.setInitialVersion("A");
        rule.setFormatPattern("{ALPHA}");
        return rule;
    }

    private DocVersionRule numericRule(int ruleType, int allowMajor, int allowMinor) {
        DocVersionRule rule = baseRule(ruleType, "数字型版本");
        rule.setInitialVersion("1.0");
        rule.setAllowMajorIncrement(allowMajor);
        rule.setAllowMinorIncrement(allowMinor);
        return rule;
    }

    private DocVersionRule dateSeqRule(String datePattern, int seqLength) {
        DocVersionRule rule = baseRule(VersionRuleType.DATE_SEQ, "日期流水版本");
        rule.setDatePattern(datePattern);
        rule.setSeqLength(seqLength);
        rule.setFormatPattern("{DATE}-{SEQ}");
        return rule;
    }

    private DocVersionRule manualRule(String regex) {
        DocVersionRule rule = baseRule(VersionRuleType.MANUAL, "手工输入版本");
        rule.setRegexPattern(regex);
        rule.setAllowManualInput(YesNo.YES);
        return rule;
    }

    private DocVersionRule baseRule(int ruleType, String name) {
        DocVersionRule rule = new DocVersionRule();
        rule.setId(1L);
        rule.setRuleName(name);
        rule.setRuleCode("TEST_" + ruleType);
        rule.setRuleType(ruleType);
        rule.setStatus(EnableStatus.ENABLED);
        rule.setAllowManualInput(YesNo.NO);
        rule.setAllowMajorIncrement(YesNo.NO);
        rule.setAllowMinorIncrement(YesNo.NO);
        return rule;
    }
}
