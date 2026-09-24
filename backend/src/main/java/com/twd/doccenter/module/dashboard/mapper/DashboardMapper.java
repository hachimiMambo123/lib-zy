package com.twd.doccenter.module.dashboard.mapper;

import com.twd.doccenter.module.dashboard.vo.FileTypeCountVo;
import com.twd.doccenter.module.dashboard.vo.OperationTypeCountVo;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 首页工作台的取数 mapper（需求 M02-001 ~ M02-004）。
 *
 * <p>两类口径：
 * <ul>
 *   <li><b>操作流水与操作类型分布</b>取自 {@code sys_oper_log}，是平台级统计（与模块八的操作日志
 *       同一口径，不按部门裁剪）；</li>
 *   <li><b>文档、版本、文件、访问、审批</b>都按**文档可见性**裁剪（部门数据范围 + 访问策略 +
 *       权限规则，复用文档模块的可见性片段），对应需求 M02 的业务规则
 *       "指标与图表数据随角色数据范围展示；无权限用户仅见其可见范围"。</li>
 * </ul>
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
}
