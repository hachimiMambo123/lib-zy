package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.constant.VersionRuleType;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.dto.VersionRuleQuery;
import com.twd.doccenter.module.document.dto.VersionRuleSaveRequest;
import com.twd.doccenter.module.document.entity.DocVersionRule;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.document.mapper.DocDocumentMapper;
import com.twd.doccenter.module.document.mapper.DocVersionRuleMapper;
import com.twd.doccenter.module.document.vo.VersionRuleOptionVo;
import com.twd.doccenter.module.document.vo.VersionRuleVo;
import com.twd.doccenter.module.system.service.ConfigService;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 版本号规则（需求 M06-001、M06-002）。
 *
 * <p>规则的增删改与页面在这一层；<b>按规则生成版本号</b>由 {@link VersionNumberGenerator} 完成，
 * 调用方是模块五的上传新版本流程（{@link #resolveRule} 负责挑出该用哪条规则）。
 *
 * <p>三条口径：
 * <ul>
 *   <li><b>规则编码唯一</b>且与 {@code sys_config} 的 {@code doc.defaultVersionRuleCode} 同一套取值，
 *       后者是"文档与分类都没配规则"时的兜底；</li>
 *   <li><b>删除前确认没有被绑定</b>：分类或文档还绑着这条规则时拒绝删除，提示先解绑；</li>
 *   <li><b>停用不做限制，但会影响生成</b>：被停用的规则不再参与生成（见 {@link #resolveRule}），
 *       停用一条还被分类绑定的规则会让该分类的版本上传被明确拒绝并说明原因——
 *       而不是悄悄换一条规则生成一个不一样的版本号。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VersionRuleService {

    private static final String BIZ_CREATE = "VERSION_RULE_INSERT";
    private static final String BIZ_UPDATE = "VERSION_RULE_UPDATE";
    private static final String BIZ_STATUS = "VERSION_RULE_UPDATE_STATUS";
    private static final String BIZ_DELETE = "VERSION_RULE_DELETE";

    /** 系统默认版本规则的配置键 */
    private static final String CONFIG_DEFAULT_RULE_CODE = "doc.defaultVersionRuleCode";

    private final DocVersionRuleMapper versionRuleMapper;
    private final DocCategoryMapper categoryMapper;
    private final DocDocumentMapper documentMapper;
    private final ConfigService configService;
    private final VersionNumberGenerator versionNumberGenerator;
    private final OperLogService operLogService;

    /** 规则分页查询（规则名称、规则编码、规则类型、状态） */
    public PageResult<VersionRuleVo> page(VersionRuleQuery query) {
        Page<DocVersionRule> page = new Page<>(query.getPageNum(), query.getPageSize());
        Page<DocVersionRule> result = versionRuleMapper.selectPage(page, Wrappers.<DocVersionRule>lambdaQuery()
                .like(hasText(query.getRuleName()), DocVersionRule::getRuleName, trim(query.getRuleName()))
                .like(hasText(query.getRuleCode()), DocVersionRule::getRuleCode, trim(query.getRuleCode()))
                .eq(query.getRuleType() != null, DocVersionRule::getRuleType, query.getRuleType())
                .eq(query.getStatus() != null, DocVersionRule::getStatus, query.getStatus())
                .orderByAsc(DocVersionRule::getSortNo)
                .orderByAsc(DocVersionRule::getId));
        List<VersionRuleVo> records = result.getRecords().stream().map(this::toVo).toList();
        return PageResult.of(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /** 规则详情 */
    public VersionRuleVo detail(Long id) {
        return toVo(requireRule(id));
    }

    /** 启用中的规则下拉项（分类编辑弹窗、文档绑定规则时使用） */
    public List<VersionRuleOptionVo> options() {
        return versionRuleMapper.selectList(Wrappers.<DocVersionRule>lambdaQuery()
                        .eq(DocVersionRule::getStatus, EnableStatus.ENABLED)
                        .orderByAsc(DocVersionRule::getSortNo)
                        .orderByAsc(DocVersionRule::getId))
                .stream().map(rule -> {
                    VersionRuleOptionVo vo = new VersionRuleOptionVo();
                    vo.setId(rule.getId());
                    vo.setRuleName(rule.getRuleName());
                    vo.setRuleCode(rule.getRuleCode());
                    vo.setRuleType(rule.getRuleType());
                    return vo;
                }).toList();
    }

    /** 新增规则 */
    @Transactional
    public Long create(VersionRuleSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        DocVersionRule rule = request.toEntity();
        requireRuleCodeAvailable(rule.getRuleCode(), null);
        validateRuleConfig(rule);

        rule.setCreatedBy(operator.getUserId());
        rule.setUpdatedBy(operator.getUserId());
        versionRuleMapper.insert(rule);

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_CREATE, rule.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增版本规则 ruleId={} code={} type={} 操作人={}",
                rule.getId(), rule.getRuleCode(), rule.getRuleType(), operator.getUsername());
        return rule.getId();
    }

    /** 编辑规则 */
    @Transactional
    public void update(Long id, VersionRuleSaveRequest request, LoginUser operator,
                       HttpServletRequest httpRequest) {
        requireRule(id);
        DocVersionRule rule = request.toEntity();
        requireRuleCodeAvailable(rule.getRuleCode(), id);
        validateRuleConfig(rule);

        rule.setId(id);
        rule.setUpdatedBy(operator.getUserId());
        int affectedRows = versionRuleMapper.updateById(rule);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("编辑版本规则 ruleId={} code={} 操作人={}", id, rule.getRuleCode(), operator.getUsername());
    }

    /** 启用 / 停用规则 */
    @Transactional
    public void updateStatus(Long id, Integer status, LoginUser operator, HttpServletRequest httpRequest) {
        DocVersionRule existing = requireRule(id);
        if (Objects.equals(existing.getStatus(), status)) {
            // 状态没变就不写库、不留日志，避免同状态反复点击刷出一堆无意义的操作日志
            log.debug("版本规则状态未变化，跳过 ruleId={} status={}", id, status);
            return;
        }
        DocVersionRule update = new DocVersionRule();
        update.setId(id);
        update.setStatus(status);
        update.setUpdatedBy(operator.getUserId());
        int affectedRows = versionRuleMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_STATUS, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_STATUS, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("版本规则状态变更 ruleId={} status={} 操作人={}", id, status, operator.getUsername());
    }

    /** 删除规则：分类或文档还绑着它就不能删 */
    @Transactional
    public void delete(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        DocVersionRule rule = requireRule(id);
        long categoryBindings = categoryMapper.countVersionRuleBindings(id);
        if (categoryBindings > 0) {
            fail(BIZ_DELETE, id, operator,
                    "该规则已被 " + categoryBindings + " 个分类绑定，请先解绑后再删除", httpRequest);
        }
        long documentBindings = documentMapper.countByVersionRule(id);
        if (documentBindings > 0) {
            fail(BIZ_DELETE, id, operator,
                    "该规则已被 " + documentBindings + " 个文档绑定，请先解绑后再删除", httpRequest);
        }

        versionRuleMapper.deleteById(id);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_DELETE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除版本规则 ruleId={} code={} 操作人={}", id, rule.getRuleCode(), operator.getUsername());
    }

    /**
     * 挑出这次生成版本号要用的规则（需求 M06-002）。
     *
     * <p>优先级：文档自身绑定的规则 → 分类绑定的默认规则 → 系统默认规则
     * （{@code sys_config.doc.defaultVersionRuleCode}）。绑定的规则被停用时<b>不静默降级</b>：
     * 换一条规则生成出来的版本号会让同一批文件出现两套编号，直接失败并说明该改哪一处。
     *
     * @param documentRuleId 文档级版本规则ID，可为空
     * @param documentLabel  文档标识（文档编号或名称），只用于报错信息
     * @param categoryRuleId 分类默认版本规则ID，可为空
     * @param categoryLabel  分类名称，只用于报错信息
     */
    public DocVersionRule resolveRule(Long documentRuleId, String documentLabel,
                                     Long categoryRuleId, String categoryLabel) {
        if (documentRuleId != null) {
            DocVersionRule rule = requireRule(documentRuleId);
            if (!isEnabled(rule)) {
                throw new BizException("文档「" + safeLabel(documentLabel) + "」使用的版本规则「"
                        + rule.getRuleName() + "」已停用，请重新配置文档的版本规则");
            }
            return rule;
        }
        if (categoryRuleId != null) {
            DocVersionRule rule = requireRule(categoryRuleId);
            if (!isEnabled(rule)) {
                throw new BizException("分类「" + safeLabel(categoryLabel) + "」绑定的版本规则「"
                        + rule.getRuleName() + "」已停用，请到分类管理里重新绑定");
            }
            return rule;
        }

        String defaultCode = configService.findEnabledValue(CONFIG_DEFAULT_RULE_CODE)
                .map(String::trim)
                .filter(code -> !code.isEmpty())
                .orElseThrow(() -> new BizException("系统未配置默认版本号规则（"
                        + CONFIG_DEFAULT_RULE_CODE + "），请联系管理员"));
        DocVersionRule rule = versionRuleMapper.selectOne(Wrappers.<DocVersionRule>lambdaQuery()
                .eq(DocVersionRule::getRuleCode, defaultCode));
        if (rule == null) {
            throw new BizException("系统默认版本号规则（" + defaultCode + "）不存在，请检查配置");
        }
        if (!isEnabled(rule)) {
            throw new BizException("系统默认版本号规则（" + defaultCode + "）已停用，请启用或改配置");
        }
        return rule;
    }

    /** 按规则生成下一个版本号（模块五在上传新版本时调用） */
    public String generateVersionNo(DocVersionRule rule, List<String> existingVersionNos,
                                    String manualVersionNo, boolean bumpMajor) {
        return versionNumberGenerator.generate(rule, existingVersionNos, manualVersionNo, bumpMajor);
    }

    private DocVersionRule requireRule(Long id) {
        DocVersionRule rule = id == null ? null : versionRuleMapper.selectById(id);
        if (rule == null) {
            throw new BizException("版本规则不存在或已被删除，请刷新后重试");
        }
        return rule;
    }

    private void requireRuleCodeAvailable(String ruleCode, Long excludeId) {
        DocVersionRule existing = versionRuleMapper.selectOne(Wrappers.<DocVersionRule>lambdaQuery()
                .eq(DocVersionRule::getRuleCode, ruleCode));
        if (existing != null && !Objects.equals(existing.getId(), excludeId)) {
            throw new BizException("规则编码已存在：" + ruleCode);
        }
    }

    /** 配置项的即时校验：正则要能编译、日期格式要能解析、需要的字段要给全 */
    private void validateRuleConfig(DocVersionRule rule) {
        String regex = rule.getRegexPattern();
        if (regex != null) {
            try {
                Pattern.compile(regex);
            } catch (PatternSyntaxException ex) {
                throw new BizException("正则表达式不正确：" + ex.getDescription());
            }
        }
        versionNumberGenerator.validateDatePattern(rule.getDatePattern());

        Integer type = rule.getRuleType();
        if (Objects.equals(type, VersionRuleType.DATE_SEQ) && rule.getSeqLength() != null
                && rule.getSeqLength() > 10) {
            throw new BizException("流水号长度不能超过 10");
        }
        if (Objects.equals(type, VersionRuleType.MANUAL) && !Objects.equals(rule.getAllowManualInput(), 1)) {
            // 手工输入类型的规则必须允许手工输入，否则永远生成不出版本号
            throw new BizException("规则类型为「手工输入」时必须允许手工输入");
        }
    }

    private boolean isEnabled(DocVersionRule rule) {
        return Objects.equals(rule.getStatus(), EnableStatus.ENABLED);
    }

    private String safeLabel(String label) {
        return label == null || label.isBlank() ? "未命名" : label;
    }

    private VersionRuleVo toVo(DocVersionRule rule) {
        VersionRuleVo vo = new VersionRuleVo();
        vo.setId(rule.getId());
        vo.setRuleName(rule.getRuleName());
        vo.setRuleCode(rule.getRuleCode());
        vo.setRuleType(rule.getRuleType());
        vo.setFormatPattern(rule.getFormatPattern());
        vo.setRegexPattern(rule.getRegexPattern());
        vo.setInitialVersion(rule.getInitialVersion());
        vo.setSeqLength(rule.getSeqLength());
        vo.setDatePattern(rule.getDatePattern());
        vo.setAllowManualInput(rule.getAllowManualInput());
        vo.setAllowMajorIncrement(rule.getAllowMajorIncrement());
        vo.setAllowMinorIncrement(rule.getAllowMinorIncrement());
        vo.setSortNo(rule.getSortNo());
        vo.setStatus(rule.getStatus());
        vo.setDescription(rule.getDescription());
        vo.setRemark(rule.getRemark());
        vo.setCreatedAt(rule.getCreatedAt());
        vo.setUpdatedAt(rule.getUpdatedAt());
        return vo;
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message,
                      HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.DOCUMENT, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
