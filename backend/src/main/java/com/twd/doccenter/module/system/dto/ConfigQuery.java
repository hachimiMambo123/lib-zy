package com.twd.doccenter.module.system.dto;

import com.twd.doccenter.common.dto.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统配置查询条件（对应线上系统配置页的筛选区：配置键、配置名称、状态）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ConfigQuery extends PageQuery {

    /** 配置键，模糊匹配 */
    private String configKey;

    /** 配置名称，模糊匹配 */
    private String configName;

    /** 状态：1启用 0停用 */
    private Integer status;
}
