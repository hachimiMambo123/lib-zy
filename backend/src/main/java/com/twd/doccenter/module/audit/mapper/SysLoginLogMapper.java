package com.twd.doccenter.module.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.audit.dto.LoginLogQuery;
import com.twd.doccenter.module.audit.entity.SysLoginLog;
import com.twd.doccenter.module.audit.vo.LoginLogVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 登录日志 mapper：只插入，不提供更新与删除入口（模块八补分页查询）。
 *
 * <p>时间范围由 service 折算成"开始日期 00:00:00"与"结束日期 23:59:59.999"两个时间点传入，
 * 而不是把日期直接丢给 SQL 比较——否则结束日期当天的记录会被排除掉。
 */
@Mapper
public interface SysLoginLogMapper extends BaseMapper<SysLoginLog> {

    /** 登录日志分页查询（登录账号、客户端IP、登录结果、时间范围） */
    IPage<LoginLogVo> selectLoginLogPage(IPage<LoginLogVo> page,
                                         @Param("query") LoginLogQuery query,
                                         @Param("beginTime") LocalDateTime beginTime,
                                         @Param("endTime") LocalDateTime endTime);
}
