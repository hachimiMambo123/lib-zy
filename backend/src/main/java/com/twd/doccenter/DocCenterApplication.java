package com.twd.doccenter;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 企业图文档管理系统 —— 后端启动类。
 *
 * <p>包结构与职责见 AGENTS.md 第 4 节：{@code common}（公共能力）、{@code config}（框架配置）、
 * {@code security}（认证与鉴权）、{@code module}（业务模块，一个模块一个子包）。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class DocCenterApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocCenterApplication.class, args);
    }
}
