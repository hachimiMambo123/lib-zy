package com.twd.doccenter.module.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.module.system.service.ConfigService;
import com.twd.doccenter.module.workflow.dto.ApprovalGlobalConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 审批全局配置读取（系统配置 {@code workflow.approval.globalSetting}）。
 *
 * <p>三条口径：
 * <ul>
 *   <li><b>每次读配置、不做缓存</b>：管理员改完审批开关立刻生效，不必重启服务；</li>
 *   <li><b>只认启用状态的配置</b>（沿用 {@code ConfigService.findEnabledValue} 的语义），
 *       配置被停用等同于没配；</li>
 *   <li><b>读不出来时退回默认值</b>（启用 + 本地审核 + 通过后不自动发布）并在日志里 WARN，
 *       不让一条配置写错就把提交审核整条链路堵死。</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApprovalConfigProvider {

    /** 审批全局配置的配置键 */
    public static final String CONFIG_KEY = "workflow.approval.globalSetting";

    private final ConfigService configService;
    private final ObjectMapper objectMapper;

    /** 当前生效的审批配置 */
    public ApprovalGlobalConfig current() {
        Optional<String> value = configService.findEnabledValue(CONFIG_KEY);
        if (value.isEmpty()) {
            log.warn("审批全局配置未配置或已停用，按默认值处理：启用审批、本地审核、通过后不自动发布");
            return new ApprovalGlobalConfig();
        }
        String json = value.get();
        try {
            ApprovalGlobalConfig config = objectMapper.readValue(json, ApprovalGlobalConfig.class);
            config.setRawJson(json);
            return config;
        } catch (Exception ex) {
            log.warn("审批全局配置无法解析，按默认值处理：key={} 原因={}", CONFIG_KEY, ex.getMessage());
            return new ApprovalGlobalConfig();
        }
    }
}
