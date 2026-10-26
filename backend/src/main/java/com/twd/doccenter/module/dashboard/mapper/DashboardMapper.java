package com.twd.doccenter.module.dashboard.mapper;

import com.twd.doccenter.module.dashboard.vo.DashboardChangeVo;
import com.twd.doccenter.module.dashboard.vo.DashboardPendingTaskVo;
import com.twd.doccenter.module.dashboard.vo.DashboardRecentDocumentVo;
import com.twd.doccenter.module.dashboard.vo.DashboardStatusCountVo;
import com.twd.doccenter.module.dashboard.vo.FileTypeCountVo;
import com.twd.doccenter.module.dashboard.vo.OperationTypeCountVo;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 首页工作台取数。
 *
 * <p>操作流水与操作类型分布取自操作日志，是平台级统计；文档、版本、文件、访问、审批
 * 以及首页的文档列表都按当前用户的文档可见性裁剪。
 */
@Mapper
public interface DashboardMapper {

    /** 操作日志条数（按时间范围，result 为空表示不限结果） */
    long countOperLogs(@Param("begin") LocalDateTime begin,
                       @Param("end") LocalDateTime end,
                       @Param("operationResult") Integer operationResult);

    /** 按业务类型分组统计操作日志（当天），用于操作类型分布 */
    List<OperationTypeCountVo> countOperLogsByType(@Param("begin") LocalDateTime begin,
                                                   @Param("end") LocalDateTime end);

    /** 文档总数（可见范围内） */
    long countDocuments(@Param("access") DocumentAccessFilter access);

    /** 某时间范围内创建的文档数（可见范围内），用于「本年新增」 */
    long countDocumentsCreatedBetween(@Param("begin") LocalDateTime begin,
                                      @Param("end") LocalDateTime end,
                                      @Param("access") DocumentAccessFilter access);

    /** 按状态统计文档数（可见范围内） */
    List<DashboardStatusCountVo> countDocumentsByStatus(@Param("access") DocumentAccessFilter access);

    /** 按天统计新增版本数（可见范围内），用于近 7 日趋势的「上传数」 */
    List<Map<String, Object>> countVersionsByDay(@Param("begin") LocalDateTime begin,
                                                 @Param("end") LocalDateTime end,
                                                 @Param("access") DocumentAccessFilter access);

    /** 按天统计文档访问日志条数（可见范围内），用于近 7 日趋势的「访问量」 */
    List<Map<String, Object>> countAccessLogsByDay(@Param("begin") LocalDateTime begin,
                                                   @Param("end") LocalDateTime end,
                                                   @Param("access") DocumentAccessFilter access);

    /** 按分类统计文件数（可见范围内），用于各类型文件数量 */
    List<FileTypeCountVo> countFilesByType(@Param("access") DocumentAccessFilter access);

    /** 审批处理次数（可见范围内），用于「当日审批数量」 */
    long countApprovalHandledBetween(@Param("begin") LocalDateTime begin,
                                     @Param("end") LocalDateTime end,
                                     @Param("access") DocumentAccessFilter access);

    /** 最近更新的文档（可见范围内） */
    List<DashboardRecentDocumentVo> selectRecentDocuments(@Param("access") DocumentAccessFilter access,
                                                          @Param("limit") int limit);

    /** 当前用户待处理的审批任务 */
    List<DashboardPendingTaskVo> selectPendingTasks(@Param("userId") Long userId,
                                                    @Param("limit") int limit);

    /** 当前用户待处理的审批任务数 */
    long countPendingTasks(@Param("userId") Long userId);

    /** 最近文档动态（可见范围内） */
    List<DashboardChangeVo> selectRecentChanges(@Param("access") DocumentAccessFilter access,
                                                @Param("limit") int limit);
}
