package com.twd.doccenter.module.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.audit.dto.DocChangeLogQuery;
import com.twd.doccenter.module.audit.entity.DocChangeLog;
import com.twd.doccenter.module.audit.vo.DocChangeLogVo;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 文档变更日志 mapper：只插入，不提供更新与删除入口（模块八补分页查询）。
 *
 * <p>与访问日志同理按文档可见性过滤。文档被删除后它留下的日志（删除草稿会写一条变更日志，
 * 之后文档行就没了）对超管仍然可见、对其他人不可见——审计痕迹不因为文档没了就消失。
 */
@Mapper
public interface DocChangeLogMapper extends BaseMapper<DocChangeLog> {

    /** 文档变更日志分页查询（文档编号、版本号、变更类型、操作人、时间范围） */
    IPage<DocChangeLogVo> selectChangeLogPage(IPage<DocChangeLogVo> page,
                                             @Param("query") DocChangeLogQuery query,
                                             @Param("beginTime") LocalDateTime beginTime,
                                             @Param("endTime") LocalDateTime endTime,
                                             @Param("access") DocumentAccessFilter access);
}
