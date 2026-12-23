package com.twd.doccenter.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.constant.ConfigValueType;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.system.dto.ConfigQuery;
import com.twd.doccenter.module.system.dto.ConfigSaveRequest;
import com.twd.doccenter.module.system.entity.SysConfig;
import com.twd.doccenter.module.system.mapper.SysConfigMapper;
import com.twd.doccenter.module.system.vo.ConfigVo;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 系统配置管理（需求 M03-020 ~ M03-022）。
 *
 * <p>影响全局运行的业务参数放在 {@code sys_config} 里，键全局唯一。三条口径：
 * <ul>
 *   <li><b>值按类型校验</b>：数字必须是数字、布尔只认 true/false、JSON 必须是合法 JSON 对象或数组，
 *       不然使用方（上传限制、审批开关等）会在运行期才发现配置读不出来；</li>
 *   <li><b>启停走编辑</b>：保持一致，配置没有独立的启停接口，状态在编辑里改；</li>
 *   <li><b>删除不做硬性保护</b>：系统提供删除入口，删除仍然生效的参数属于管理员的有意操作，
 *       服务端只保证"删除只删这一行"，不波及任何业务数据。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigService {

    private static final String BIZ_CREATE = "CONFIG_INSERT";
    private static final String BIZ_UPDATE = "CONFIG_UPDATE";
    private static final String BIZ_DELETE = "CONFIG_DELETE";

    private final SysConfigMapper sysConfigMapper;
    private final ObjectMapper objectMapper;
    private final OperLogService operLogService;

    /** 分页查询配置（配置键 / 配置名称 / 状态） */
    public PageResult<ConfigVo> page(ConfigQuery query) {
        Page<SysConfig> page = new Page<>(query.getPageNum(), query.getPageSize());
        Page<SysConfig> result = sysConfigMapper.selectPage(page, Wrappers.<SysConfig>lambdaQuery()
                .like(hasText(query.getConfigKey()), SysConfig::getConfigKey, trim(query.getConfigKey()))
                .like(hasText(query.getConfigName()), SysConfig::getConfigName, trim(query.getConfigName()))
                .eq(query.getStatus() != null, SysConfig::getStatus, query.getStatus())
                .orderByAsc(SysConfig::getId));
        List<ConfigVo> records = result.getRecords().stream().map(this::toVo).toList();
        return PageResult.of(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /** 配置详情 */
    public ConfigVo detail(Long id) {
        return toVo(requireConfig(id));
    }

    /** 新增配置 */
    @Transactional
    public Long create(ConfigSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        String configKey = request.getConfigKey().trim();
        protectSearchKey(configKey);
        requireConfigKeyAvailable(configKey, null);
        validateValue(request.getValueType(), request.getConfigValue());

        SysConfig config = new SysConfig();
        config.setConfigKey(configKey);
        config.setConfigName(request.getConfigName().trim());
        config.setConfigValue(request.getConfigValue().trim());
        config.setValueType(request.getValueType());
        config.setStatus(request.getStatus() == null ? EnableStatus.ENABLED : request.getStatus());
        config.setRemark(trimToNull(request.getRemark()));
        sysConfigMapper.insert(config);

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_CREATE, config.getId(),
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("新增系统配置成功 configId={} key={} 操作人={}", config.getId(), configKey, operator.getUsername());
        return config.getId();
    }

    /** 编辑配置（值、类型、启停、备注） */
    @Transactional
    public void update(Long id, ConfigSaveRequest request, LoginUser operator, HttpServletRequest httpRequest) {
        protectSearchKey(requireConfig(id).getConfigKey());
        String configKey = request.getConfigKey().trim();
        protectSearchKey(configKey);
        requireConfigKeyAvailable(configKey, id);
        validateValue(request.getValueType(), request.getConfigValue());

        SysConfig update = new SysConfig();
        update.setId(id);
        update.setConfigKey(configKey);
        update.setConfigName(request.getConfigName().trim());
        update.setConfigValue(request.getConfigValue().trim());
        update.setValueType(request.getValueType());
        update.setStatus(request.getStatus() == null ? EnableStatus.ENABLED : request.getStatus());
        update.setRemark(trimToNull(request.getRemark()));
        int affectedRows = sysConfigMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, id, operator, "更新影响行数异常：" + affectedRows, httpRequest);
        }

        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_UPDATE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
    }

    /** 删除配置 */
    @Transactional
    public void delete(Long id, LoginUser operator, HttpServletRequest httpRequest) {
        SysConfig config = requireConfig(id);
        protectSearchKey(config.getConfigKey());
        sysConfigMapper.deleteById(id);
        operLogService.recordSuccess(OperModule.SYSTEM, BIZ_DELETE, id,
                operator.getUserId(), operator.getRealName(), httpRequest);
        log.info("删除系统配置 configId={} key={} 操作人={}", id, config.getConfigKey(), operator.getUsername());
    }

    private void protectSearchKey(String key) {
        if ("ai.search.enabled".equalsIgnoreCase(key.trim()))
            throw new BizException("智能检索开关须通过专用启用确认接口修改，不能新增、改名或删除");
    }

    @Transactional
    public void updateSearchEnabled(boolean enabled, LoginUser operator, HttpServletRequest request) {
        SysConfig config = sysConfigMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey,"ai.search.enabled"));
        if (config == null) throw new BizException("缺少智能检索配置，请先执行数据库升级脚本");
        config.setConfigValue(Boolean.toString(enabled)); config.setStatus(1);
        if (sysConfigMapper.updateById(config) != 1) throw new BizException("配置保存失败，请重试");
        operLogService.recordSuccess(OperModule.SYSTEM, enabled ? "SEARCH_ENABLE_CONFIRMED" : "SEARCH_DISABLE",
                config.getId(),operator.getUserId(),operator.getRealName(),request);
    }

    private SysConfig requireConfig(Long id) {
        SysConfig config = id == null ? null : sysConfigMapper.selectById(id);
        if (config == null) {
            throw new BizException("配置不存在或已被删除，请刷新后重试");
        }
        return config;
    }

    private void requireConfigKeyAvailable(String configKey, Long excludeId) {
        Long count = sysConfigMapper.selectCount(Wrappers.<SysConfig>lambdaQuery()
                .eq(SysConfig::getConfigKey, configKey)
                .ne(excludeId != null, SysConfig::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException("配置键已存在：" + configKey);
        }
    }

    /**
     * 按值类型校验配置值。
     *
     * <p>布尔只接受 true / false（不含 0 / 1）：值类型是给使用方看的契约，
     * 允许两种写法会让读取方不得不写两套判断。
     */
    private void validateValue(Integer valueType, String configValue) {
        String value = configValue.trim();
        if (Objects.equals(valueType, ConfigValueType.NUMBER)) {
            try {
                new BigDecimal(value);
            } catch (NumberFormatException ex) {
                throw new BizException("值类型为数字时，配置值必须是数字：" + value);
            }
            return;
        }
        if (Objects.equals(valueType, ConfigValueType.BOOLEAN)) {
            if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                throw new BizException("值类型为布尔时，配置值只能是 true 或 false：" + value);
            }
            return;
        }
        if (Objects.equals(valueType, ConfigValueType.JSON)) {
            try {
                objectMapper.readTree(value);
            } catch (Exception ex) {
                throw new BizException("值类型为 JSON 时，配置值必须是合法的 JSON：" + value);
            }
        }
    }

    private ConfigVo toVo(SysConfig config) {
        ConfigVo vo = new ConfigVo();
        vo.setId(config.getId());
        vo.setConfigKey(config.getConfigKey());
        vo.setConfigName(config.getConfigName());
        vo.setConfigValue(config.getConfigValue());
        vo.setValueType(config.getValueType());
        vo.setStatus(config.getStatus());
        vo.setRemark(config.getRemark());
        vo.setUpdatedAt(config.getUpdatedAt());
        return vo;
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message, HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.SYSTEM, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    /**
     * 读取一个<b>启用</b>配置的值，供各模块取运行参数（文件服务的上传大小与后缀白名单等）。
     *
     * <p>只认状态为启用的配置：停用表示"这条参数当前不生效"。键不存在或已停用时返回空
     * {@link Optional}，由调用方决定兜底行为——各模块对"没配置"的取舍不同
     * （例如上传大小上限退回 Spring 侧的兜底值，而后缀白名单没配就拒绝上传）。
     */
    public Optional<String> findEnabledValue(String configKey) {
        SysConfig config = sysConfigMapper.selectOne(Wrappers.<SysConfig>lambdaQuery()
                .eq(SysConfig::getConfigKey, configKey)
                .eq(SysConfig::getStatus, EnableStatus.ENABLED));
        return Optional.ofNullable(config).map(SysConfig::getConfigValue);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
