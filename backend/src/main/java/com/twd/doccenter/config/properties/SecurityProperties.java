package com.twd.doccenter.config.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 认证与放行规则配置。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    /**
     * 免登录放行的路径（PathPattern 写法）。
     *
     * <p>只放两类：运维自检接口与开放接口。开放接口按约定不校验调用方身份，
     * 靠网络访问控制限定范围，不要擅自加鉴权（见 AGENTS.md 第 7 节）。
     */
    private List<String> permitUrls = new ArrayList<>();

    /** 承载令牌的请求头名称 */
    private String tokenHeader = "Authorization";

    /** 令牌前缀，解析时会被去掉 */
    private String tokenPrefix = "Bearer ";
}
