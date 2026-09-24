package com.twd.doccenter.module.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.twd.doccenter.module.audit.dto.DocAccessLogQuery;
import com.twd.doccenter.module.audit.entity.DocAccessLog;
import com.twd.doccenter.module.audit.vo.DocAccessLogVo;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 文档访问日志 mapper：只插入，不提供更新与删除入口（模块八补分页查询）。
 *
 * <p>这一页按**文档可见性**过滤：能看见的文档，其访问日志才看得见（部门数据范围 + 访问策略 +
 * 权限规则，复用文档模块的可见性片段）。否则一份看不见的文档，它的访问记录会反过来泄露
 * "有哪些文档、谁在看"这类信息。
 */
@Mapper
public interface DocAccessLogMapper extends BaseMapper<DocAccessLog> {

    /** 文档访问日志分页查询（关键字、文档编号、操作人、访问类型、访问结果、时间范围） */
    IPage<DocAccessLogVo> selectAccessLogPage(IPage<DocAccessLogVo> page,
                                             @Param("query") DocAccessLogQuery query,
                                             @Param("beginTime") LocalDateTime beginTime,
                                             @Param("endTime") LocalDateTime endTime,
                                             @Param("access") DocumentAccessFilter access);
}
