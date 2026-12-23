package com.twd.doccenter.config.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.ai-search")
public class AiSearchProperties {
    private boolean enabled = false;
    private String embeddingEndpoint = "";
    private String embeddingApiKey = "";
    private String embeddingModel = "";
    private String answerEndpoint = "";
    private String answerApiKey = "";
    private String answerModel = "";
    private String qdrantEndpoint = "http://127.0.0.1:6333";
    private String qdrantApiKey = "";
    private String collection = "document_search";
    private int dimensions = 1536;
    private int timeoutSeconds = 30;
}
