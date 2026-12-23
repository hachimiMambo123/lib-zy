package com.twd.doccenter.config.properties;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.office-preview")
public class OfficePreviewProperties {
    @NotBlank
    private String executable = "soffice";
    @Min(1)
    private int timeoutSeconds = 60;
    @Min(1)
    private long maxInputMb = 100;
    @Min(1)
    private long maxOutputMb = 200;
}
