package com.twd.doccenter.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.twd.doccenter.module.system.entity.SysConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统配置 mapper。
 *
 * <p>查询都是按配置键或状态过滤的单表条件，用条件构造器表达即可，不需要自定义 SQL。
 */
@Mapper
public interface SysConfigMapper extends BaseMapper<SysConfig> {
}
