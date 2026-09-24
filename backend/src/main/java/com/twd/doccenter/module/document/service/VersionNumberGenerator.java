package com.twd.doccenter.module.document.service;

import com.twd.doccenter.common.constant.VersionRuleType;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.document.entity.DocVersionRule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 版本号生成（需求 M06-001、M06-002）：按分类或文档绑定的规则算出下一个版本号。
 *
 * <p>调用方是<b>模块五</b>的上传新版本流程：传入规则、该文档已有的版本号列表，
 * 以及上传者手工填的版本号（如果规则允许手工输入）。这一层不碰数据库，规则与历史版本由调用方给，
 * 因此可以按规则类型逐个单测（见 {@code VersionNumberGeneratorTest}）。
 *
 * <p>生成口径与线上「版本规则」页里那五条现成规则一致：
 * <ul>
 *   <li>字母递增：A、B、…、Z、AA、AB、…、AZ、BA（Excel 列名那种进位）；</li>
 *   <li>主版本递增：{@code {MAJOR}.0}，1.0 → 2.0；</li>
 *   <li>主次版本递增：{@code {MAJOR}.{MINOR}}，默认升次版本（1.0 → 1.1），
 *       规则允许主版本升级且调用方要求时升主版本（1.1 → 2.0）；</li>
 *   <li>日期+流水：{@code {DATE}-{SEQ}}，日期取 date_pattern（默认 yyyyMMdd），流水当天从 001 起；</li>
 *   <li>手工输入：必须给手工版本号，并按 {@code regex_pattern} 校验。</li>
 * </ul>
 *
 * <p>{@code format_pattern} 只作为规则的说明性配置保存与展示，不当作模板引擎解析——
 * 线上那五条规则的格式模式与规则类型是一一对应的，生成逻辑按类型走，避免出现"配了个没人认得的模板"。
 *
 * <p>解析不了的已有版本号（例如在字母规则下手工填过 "V1"）会被跳过，不参与"取最大值"，
 * 也不会让整次生成失败；生成结果始终是符合该规则形态的版本号。
 */
@Slf4j
@Component
public class VersionNumberGenerator {

    /** 日期流水的默认日期格式与默认流水位数 */
    private static final String DEFAULT_DATE_PATTERN = "yyyyMMdd";
    private static final int DEFAULT_SEQ_LENGTH = 3;

    /** 字母递增的初值 */
    private static final String DEFAULT_ALPHA_INITIAL = "A";

    /** 数字型版本的初值 */
    private static final String DEFAULT_NUMERIC_INITIAL = "1.0";

    /**
     * 生成下一个版本号。
     *
     * @param rule              分类或文档绑定的版本规则
     * @param existingVersionNos 同一文档下已有的版本号（顺序不限，内部按规则类型取最大值）
     * @param manualVersionNo   上传者手工填写的版本号，可为空
     * @param bumpMajor         主次版本递增时是否升主版本（规则允许时才有意义）
     */
    public String generate(DocVersionRule rule, List<String> existingVersionNos,
                           String manualVersionNo, boolean bumpMajor) {
        return generate(rule, existingVersionNos, manualVersionNo, bumpMajor, LocalDate.now());
    }

    /** 同上，日期流水按给定日期计算（便于测试与补录历史数据） */
    public String generate(DocVersionRule rule, List<String> existingVersionNos,
                           String manualVersionNo, boolean bumpMajor, LocalDate referenceDate) {
        if (rule == null) {
            throw new BizException("未找到可用的版本号规则");
        }
        Integer ruleType = rule.getRuleType();
        String manual = normalize(manualVersionNo);
        if (manual != null) {
            requireManualAllowed(rule, manual);
            return manual;
        }
        if (Objects.equals(ruleType, VersionRuleType.MANUAL)) {
            throw new BizException("当前版本规则要求手工输入版本号");
        }

        List<String> existing = existingVersionNos == null ? List.of() : existingVersionNos;
        if (Objects.equals(ruleType, VersionRuleType.ALPHA)) {
            return nextAlpha(rule, existing);
        }
        if (Objects.equals(ruleType, VersionRuleType.MAJOR)) {
            return nextMajor(rule, existing);
        }
        if (Objects.equals(ruleType, VersionRuleType.MAJOR_MINOR)) {
            return nextMajorMinor(rule, existing, bumpMajor);
        }
        if (Objects.equals(ruleType, VersionRuleType.DATE_SEQ)) {
            return nextDateSeq(rule, existing, referenceDate);
        }
        if (Objects.equals(ruleType, VersionRuleType.CUSTOM)) {
            throw new BizException("该版本规则类型（自定义扩展预留）尚未支持，请改用其他规则");
        }
        throw new BizException("版本规则类型不正确：" + ruleType);
    }

    /* ------------------------------ 各规则类型 ------------------------------ */

    /** 字母递增：取已有版本号里最靠后的一个，再往上进一位 */
    private String nextAlpha(DocVersionRule rule, List<String> existing) {
        String latest = null;
        long latestValue = 0L;
        for (String versionNo : existing) {
            Long value = alphaToNumber(versionNo);
            if (value != null && value > latestValue) {
                latestValue = value;
                latest = versionNo;
            }
        }
        if (latest == null) {
            String initial = firstNonBlank(rule.getInitialVersion(), DEFAULT_ALPHA_INITIAL);
            Long initialValue = alphaToNumber(initial);
            if (initialValue == null) {
                throw new BizException("版本规则的初始版本号不是合法的字母序号：" + initial);
            }
            return initial;
        }
        return numberToAlpha(latestValue + 1);
    }

    /** 主版本递增：{MAJOR}.0，只在现有最大主版本上加一 */
    private String nextMajor(DocVersionRule rule, List<String> existing) {
        int[] latest = latestNumeric(existing);
        if (latest == null) {
            return normalizeNumericInitial(rule.getInitialVersion(), DEFAULT_NUMERIC_INITIAL, 2);
        }
        return (latest[0] + 1) + ".0";
    }

    /** 主次版本递增：默认升次版本，调用方要求且规则允许时升主版本 */
    private String nextMajorMinor(DocVersionRule rule, List<String> existing, boolean bumpMajor) {
        int[] latest = latestNumeric(existing);
        if (latest == null) {
            return normalizeNumericInitial(rule.getInitialVersion(), DEFAULT_NUMERIC_INITIAL, 2);
        }
        if (bumpMajor) {
            if (!isAllowed(rule.getAllowMajorIncrement())) {
                throw new BizException("当前版本规则不支持主版本升级，请按次版本递增");
            }
            return (latest[0] + 1) + ".0";
        }
        if (!isAllowed(rule.getAllowMinorIncrement())) {
            throw new BizException("当前版本规则不支持次版本递增，请按主版本升级");
        }
        return latest[0] + "." + (latest[1] + 1);
    }

    /** 日期+流水：日期段取参考日期，流水段在"同一天已用过的最大流水"上加一 */
    private String nextDateSeq(DocVersionRule rule, List<String> existing, LocalDate referenceDate) {
        String datePattern = firstNonBlank(rule.getDatePattern(), DEFAULT_DATE_PATTERN);
        String datePart;
        try {
            datePart = referenceDate.format(DateTimeFormatter.ofPattern(datePattern));
        } catch (IllegalArgumentException | DateTimeException ex) {
            // 例如 yyyy-YYYY-zz：模式本身能编译，但格式化时取不到时区；这类配置在保存规则时已被拦下，
            // 这里兜住历史脏数据，不让它变成 500
            throw new BizException("版本规则的日期格式不正确：" + datePattern);
        }
        if (datePart.isBlank()) {
            throw new BizException("版本规则的日期格式不能生成空的日期段：" + datePattern);
        }
        int seqLength = rule.getSeqLength() == null || rule.getSeqLength() <= 0
                ? DEFAULT_SEQ_LENGTH : rule.getSeqLength();

        long maxSeq = 0L;
        for (String versionNo : existing) {
            if (versionNo == null || !versionNo.startsWith(datePart)) {
                continue;
            }
            String tail = versionNo.substring(datePart.length()).replaceFirst("^[-_ .]*", "");
            Long seq = parseDigits(tail);
            if (seq != null && seq > maxSeq) {
                maxSeq = seq;
            }
        }
        long nextSeq = maxSeq + 1;
        String seqPart = String.format("%0" + seqLength + "d", nextSeq);
        if (seqPart.length() > seqLength) {
            throw new BizException("当日流水号已超出 " + seqLength + " 位，请联系管理员调整规则");
        }
        return datePart + "-" + seqPart;
    }

    /* ------------------------------ 校验与工具 ------------------------------ */

    /** 手工输入：规则要么本身就是"手工输入"类型，要么显式允许手工输入；给了正则就按正则校验 */
    private void requireManualAllowed(DocVersionRule rule, String manualVersionNo) {
        boolean manualType = Objects.equals(rule.getRuleType(), VersionRuleType.MANUAL);
        if (!manualType && !isAllowed(rule.getAllowManualInput())) {
            throw new BizException("当前版本规则不允许手工输入版本号，请留空由系统生成");
        }
        String regex = normalize(rule.getRegexPattern());
        if (regex != null && !Pattern.compile(regex).matcher(manualVersionNo).matches()) {
            throw new BizException("版本号格式不正确，需符合规则：" + regex);
        }
    }

    /** 解析成（主版本, 次版本）；不是"数字.数字"形式返回 null */
    private int[] parseNumeric(String versionNo) {
        if (versionNo == null) {
            return null;
        }
        String trimmed = versionNo.trim();
        String[] parts = trimmed.split("\\.");
        if (parts.length == 0 || parts.length > 2) {
            return null;
        }
        Long major = parseDigits(parts[0].replaceFirst("^[Vv]", ""));
        Long minor = parts.length == 2 ? parseDigits(parts[1]) : 0L;
        if (major == null || minor == null) {
            return null;
        }
        return new int[]{major.intValue(), minor.intValue()};
    }

    /** 已有版本号里最大的（主版本, 次版本），没有可解析的返回 null */
    private int[] latestNumeric(List<String> existing) {
        int[] latest = null;
        for (String versionNo : existing) {
            int[] parsed = parseNumeric(versionNo);
            if (parsed == null) {
                continue;
            }
            if (latest == null || parsed[0] > latest[0] || (parsed[0] == latest[0] && parsed[1] > latest[1])) {
                latest = parsed;
            }
        }
        return latest;
    }

    /** 数字型规则的初始版本号：允许写 1 或 1.0，统一补成"主.次" */
    private String normalizeNumericInitial(String initialVersion, String fallback, int expectedParts) {
        String initial = firstNonBlank(initialVersion, fallback);
        int[] parsed = parseNumeric(initial);
        if (parsed == null) {
            throw new BizException("版本规则的初始版本号不正确：" + initial);
        }
        StringBuilder sb = new StringBuilder().append(parsed[0]);
        for (int i = 1; i < expectedParts; i++) {
            sb.append('.').append(parsed[i]);
        }
        return sb.toString();
    }

    /** 字母序号转数字：A=1、Z=26、AA=27（Excel 列名口径） */
    Long alphaToNumber(String versionNo) {
        if (versionNo == null) {
            return null;
        }
        String letters = versionNo.trim().toUpperCase();
        if (letters.isEmpty() || !letters.chars().allMatch(c -> c >= 'A' && c <= 'Z')) {
            return null;
        }
        long value = 0L;
        for (char c : letters.toCharArray()) {
            value = value * 26 + (c - 'A' + 1);
        }
        return value;
    }

    /** 数字转字母序号：27 → AA */
    String numberToAlpha(long value) {
        StringBuilder sb = new StringBuilder();
        long current = value;
        while (current > 0) {
            long remainder = (current - 1) % 26;
            sb.insert(0, (char) ('A' + remainder));
            current = (current - 1) / 26;
        }
        return sb.length() == 0 ? "A" : sb.toString();
    }

    private Long parseDigits(String text) {
        if (text == null || text.isBlank() || !text.trim().chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private boolean isAllowed(Integer flag) {
        return Objects.equals(flag, 1);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String firstNonBlank(String value, String fallback) {
        String normalized = normalize(value);
        return normalized == null ? fallback : normalized;
    }

    /**
     * 日期格式校验（配置规则时的即时反馈）。
     *
     * <p>光用 {@code ofPattern} 校验不够：像 {@code yyyy-YYYY-zz} 这种模式能编译，
     * 但格式化时取不到时区会抛 DateTimeException，等到生成版本号才炸就成了 500。
     * 因此这里拿当天日期真的格式化一次，并拒绝生成空日期段的模式。
     */
    public void validateDatePattern(String datePattern) {
        if (datePattern == null || datePattern.isBlank()) {
            return;
        }
        String sample;
        try {
            sample = LocalDate.now().format(DateTimeFormatter.ofPattern(datePattern));
        } catch (IllegalArgumentException | DateTimeException ex) {
            throw new BizException("日期格式不正确：" + datePattern);
        }
        if (sample.isBlank()) {
            throw new BizException("日期格式不正确：不能生成空的日期段");
        }
    }
}
