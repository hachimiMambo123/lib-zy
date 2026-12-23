package com.twd.doccenter.config.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.ai-review")
public class AiReviewProperties {
    private boolean enabled = false;
    private String endpoint = "";
    private String apiKey = "";
    private String model = "";
    private int connectTimeoutSeconds = 5;
    private int readTimeoutSeconds = 60;
}
