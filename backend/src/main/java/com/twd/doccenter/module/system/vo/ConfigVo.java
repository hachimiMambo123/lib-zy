package com.twd.doccenter.module.system.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统配置列表行（对应线上系统配置列：配置键、配置名称、配置值、值类型、状态、更新时间、备注）。
 *
 * <p>配置值按线上口径原样返回给有 {@code system:config:view} 权限的管理员；
 * 面向业务人员的文档与截图不展示这些技术取值（见需求 M03-022 的业务规则）。
 */
@Data
public class ConfigVo {

    /** 配置ID */
    private Long id;

    /** 配置键 */
    private String configKey;

    /** 配置名称 */
    private String configName;

    /** 配置值 */
    private String configValue;

    /** 值类型：1字符串 2数字 3布尔 4JSON */
    private Integer valueType;

    /** 状态：1启用 0停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
