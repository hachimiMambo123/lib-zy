package com.twd.doccenter.module.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.audit.dto.OperLogQuery;
import com.twd.doccenter.module.audit.entity.SysOperLog;
import com.twd.doccenter.module.audit.vo.OperLogVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 操作日志 mapper：只插入，不提供更新与删除入口（模块八补分页查询）。
 *
 * <p>查询里刻意不 SELECT {@code request_uri} / {@code request_method}：
 * 需求 M08 与 AGENTS.md 第 7 节都要求"不向前端暴露底层请求细节"。
 */
@Mapper
public interface SysOperLogMapper extends BaseMapper<SysOperLog> {

    /** 操作日志分页查询（模块、业务类型、业务ID、操作人、结果、时间范围） */
    IPage<OperLogVo> selectOperLogPage(IPage<OperLogVo> page,
                                       @Param("query") OperLogQuery query,
                                       @Param("beginTime") LocalDateTime beginTime,
                                       @Param("endTime") LocalDateTime endTime);
}
