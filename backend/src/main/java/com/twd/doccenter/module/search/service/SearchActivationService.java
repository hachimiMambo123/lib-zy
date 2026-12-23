package com.twd.doccenter.module.search.service;

import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.AiSearchProperties;
import com.twd.doccenter.module.search.ai.*;
import com.twd.doccenter.module.system.service.ConfigService;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class SearchActivationService {
    private final AiSearchProperties properties;
    private final ConfigService config;
    private final QdrantClient qdrant;
    public boolean active() {
        return properties.isEnabled() && config.findEnabledValue("ai.search.enabled").map("true"::equalsIgnoreCase).orElse(false);
    }
    public void requireActive() { if (!active()) throw new BizException("智能检索尚未启用，请联系管理员在系统配置中启用并确认云端数据范围"); }
    public void activate(boolean enabled, boolean confirmed, LoginUser user, HttpServletRequest request) {
        if (enabled) {
            if (!confirmed) throw new BizException("启用前请确认正文、向量化文本和问题将发送至配置的云端模型");
            if (!properties.isEnabled()) throw new BizException("请先配置部署开关与模型连接参数");
            if (Stream.of(properties.getEmbeddingEndpoint(), properties.getEmbeddingApiKey(), properties.getEmbeddingModel(),
                    properties.getAnswerEndpoint(), properties.getAnswerApiKey(), properties.getAnswerModel()).anyMatch(String::isBlank))
                throw new BizException("模型连接参数不完整");
            try {
                SearchHttpClient.validateEndpoint(properties.getEmbeddingEndpoint(),true);
                SearchHttpClient.validateEndpoint(properties.getAnswerEndpoint(),true);
                qdrant.ensureCollection();
            } catch (SearchProviderException ex) { throw new BizException("连接配置或向量集合维度校验失败，请检查部署配置"); }
        }
        config.updateSearchEnabled(enabled,user,request);
    }
    public String fingerprint() {
        return SearchTextChunker.hash(properties.getEmbeddingEndpoint()+"|"+properties.getEmbeddingModel()+"|"+properties.getDimensions()+"|"+properties.getCollection()+"|chunk-v1");
    }
}
