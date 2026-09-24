package com.twd.doccenter.module.dashboard.service;

import com.twd.doccenter.module.dashboard.mapper.DashboardMapper;
import com.twd.doccenter.module.dashboard.vo.DashboardMetricVo;
import com.twd.doccenter.module.dashboard.vo.DashboardVo;
import com.twd.doccenter.module.dashboard.vo.FileTypeCountVo;
import com.twd.doccenter.module.dashboard.vo.OperationTypeCountVo;
import com.twd.doccenter.module.dashboard.vo.TrendPointVo;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import com.twd.doccenter.module.document.service.DocumentAccessService;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 首页工作台取数（需求 M02-001 ~ M02-004）。
 *
 * <p>四个指标与三个图表的取值口径（线上数值无法逐项验证的部分记在 {@code docs/待办清单.md} 第三节）：
 *
 * <table>
 *   <tr><th>名称</th><th>口径</th></tr>
 *   <tr><td>今日操作流水</td><td>当天 {@code sys_oper_log} 条数；副标题给当天的成功 / 失败条数；
 *       环比 = 与昨天比（平台级统计，不按部门裁剪，与模块八的操作日志页同一口径）</td></tr>
 *   <tr><td>文档总数</td><td>可见范围内的文档数；副标题给本年新增；环比 = 与本年初（即去年同期）的总数比</td></tr>
 *   <tr><td>当日上传文档</td><td>当天新增的文档版本数（与趋势图的「上传数」同源）；环比 = 与昨天比</td></tr>
 *   <tr><td>当日审批数量</td><td>当天写入的通过 / 驳回动作数；环比 = 与昨天比</td></tr>
 *   <tr><td>各类型文件数量</td><td>可见范围的版本上引用的原文件，按后缀分八类</td></tr>
 *   <tr><td>近 7 日趋势</td><td>含今天在内的 7 天：上传数（当天新增版本）与访问量（当天访问日志条数）</td></tr>
 *   <tr><td>操作类型分布</td><td>当天操作日志按业务类型归入六类，合计与「今日操作流水」一致</td></tr>
 * </table>
 *
 * <p>环比算法：{@code (本期 - 上期) / 上期} 的百分比；**上期为 0 而本期有值时记 +100%**
 * （线上"从零起步"显示的正是 +100%），两期都为 0 记 0%。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    /** 文档总数环比的"上期"：本年初之前创建、且现在还在的文档数 */
    private static final LocalDateTime EPOCH = LocalDateTime.of(1970, 1, 1, 0, 0);

    /** 近 7 日趋势的天数（含今天） */
    private static final int TREND_DAYS = 7;

    /** 各类型文件数量的分类与顺序（前六类与线上一致，后两类补齐所有后缀） */
    private static final List<String> FILE_TYPE_LABELS = List.of(
            "PDF文档", "Word文档", "Excel表格", "PPT演示", "CAD图纸", "图片文件", "视频文件", "其他文件");

    /** 操作类型分布的六类与顺序（与线上图例一致） */
    private static final List<String> OPERATION_TYPE_LABELS = List.of(
            "新增文档", "编辑修改", "删除操作", "审批处理", "下载导出", "其他操作");

    private final DashboardMapper dashboardMapper;
    private final DocumentAccessService documentAccessService;

    /** 首页数据（四个指标 + 三个图表） */
    public DashboardVo dashboard(LoginUser user) {
        DocumentAccessFilter access = documentAccessService.buildFilter(user);
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime tomorrowStart = todayStart.plusDays(1);
        LocalDateTime yesterdayStart = todayStart.minusDays(1);

        DashboardVo vo = new DashboardVo();
        vo.setOperationFlow(operationFlow(todayStart, tomorrowStart, yesterdayStart));
        vo.setDocumentTotal(documentTotal(access, todayStart));
        vo.setDailyUpload(dailyUpload(access, todayStart, tomorrowStart, yesterdayStart));
        vo.setDailyApproval(dailyApproval(access, todayStart, tomorrowStart, yesterdayStart));
        vo.setFileTypeCounts(fileTypeCounts(access));
        vo.setTrend(trend(access, todayStart));
        vo.setOperationTypes(operationTypes(todayStart, tomorrowStart));
        return vo;
    }

    /* ------------------------------ 四个指标 ------------------------------ */

    /** 今日操作流水 = 当天操作日志条数；副标题是当天的成功与失败条数 */
    private DashboardMetricVo operationFlow(LocalDateTime todayStart, LocalDateTime tomorrowStart,
                                            LocalDateTime yesterdayStart) {
        long today = dashboardMapper.countOperLogs(todayStart, tomorrowStart, null);
        long success = dashboardMapper.countOperLogs(todayStart, tomorrowStart, 1);
        long failure = dashboardMapper.countOperLogs(todayStart, tomorrowStart, 0);
        long yesterday = dashboardMapper.countOperLogs(yesterdayStart, todayStart, null);

        DashboardMetricVo metric = new DashboardMetricVo();
        metric.setValue(today);
        metric.setSubtitle("成功 " + success + " / 失败 " + failure);
        metric.setChangePercent(changePercent(today, yesterday));
        return metric;
    }

    /** 文档总数 = 可见范围内的文档数；副标题给本年新增；环比与本年初之前的总数比 */
    private DashboardMetricVo documentTotal(DocumentAccessFilter access, LocalDateTime todayStart) {
        LocalDateTime yearStart = LocalDate.of(LocalDate.now().getYear(), 1, 1).atStartOfDay();
        long total = dashboardMapper.countDocuments(access);
        long addedThisYear = dashboardMapper.countDocumentsCreatedBetween(yearStart, todayStart.plusDays(1), access);
        long beforeThisYear = dashboardMapper.countDocumentsCreatedBetween(EPOCH, yearStart, access);

        DashboardMetricVo metric = new DashboardMetricVo();
        metric.setValue(total);
        metric.setSubtitle("本年新增 " + addedThisYear);
        metric.setChangePercent(changePercent(total, beforeThisYear));
        return metric;
    }

    /** 当日上传文档 = 当天新增的文档版本数（与趋势图的「上传数」同源） */
    private DashboardMetricVo dailyUpload(DocumentAccessFilter access, LocalDateTime todayStart,
                                          LocalDateTime tomorrowStart, LocalDateTime yesterdayStart) {
        long today = sumCounts(dashboardMapper.countVersionsByDay(todayStart, tomorrowStart, access));
        long yesterday = sumCounts(dashboardMapper.countVersionsByDay(yesterdayStart, todayStart, access));

        DashboardMetricVo metric = new DashboardMetricVo();
        metric.setValue(today);
        metric.setSubtitle("今日新增上传文档数量");
        metric.setChangePercent(changePercent(today, yesterday));
        return metric;
    }

    /** 当日审批数量 = 当天写入的通过 / 驳回动作数 */
    private DashboardMetricVo dailyApproval(DocumentAccessFilter access, LocalDateTime todayStart,
                                            LocalDateTime tomorrowStart, LocalDateTime yesterdayStart) {
        long today = dashboardMapper.countApprovalHandledBetween(todayStart, tomorrowStart, access);
        long yesterday = dashboardMapper.countApprovalHandledBetween(yesterdayStart, todayStart, access);

        DashboardMetricVo metric = new DashboardMetricVo();
        metric.setValue(today);
        metric.setSubtitle("今日审批处理总次数");
        metric.setChangePercent(changePercent(today, yesterday));
        return metric;
    }

    /* ------------------------------ 三个图表 ------------------------------ */

    /** 各类型文件数量：固定八类都返回（没有的分类补 0），柱状图的分类轴不会因为没数据而跳变 */
    private List<FileTypeCountVo> fileTypeCounts(DocumentAccessFilter access) {
        Map<String, Long> counts = new LinkedHashMap<>();
        dashboardMapper.countFilesByType(access)
                .forEach(item -> counts.put(item.getLabel(), item.getCount()));
        List<FileTypeCountVo> result = new ArrayList<>();
        for (String label : FILE_TYPE_LABELS) {
            FileTypeCountVo vo = new FileTypeCountVo();
            vo.setLabel(label);
            vo.setCount(counts.getOrDefault(label, 0L));
            result.add(vo);
        }
        return result;
    }

    /** 近 7 日趋势：含今天在内的 7 天，缺数据的天补 0（折线不会断开） */
    private List<TrendPointVo> trend(DocumentAccessFilter access, LocalDateTime todayStart) {
        LocalDateTime begin = todayStart.minusDays(TREND_DAYS - 1L);
        Map<String, Long> uploads = toDayMap(dashboardMapper.countVersionsByDay(begin, todayStart.plusDays(1), access));
        Map<String, Long> accesses = toDayMap(dashboardMapper.countAccessLogsByDay(begin, todayStart.plusDays(1), access));

        List<TrendPointVo> points = new ArrayList<>();
        for (int offset = 0; offset < TREND_DAYS; offset++) {
            LocalDate day = begin.toLocalDate().plusDays(offset);
            String key = day.toString();
            TrendPointVo point = new TrendPointVo();
            // 横轴标签与线上一致：M/D
            point.setDate(day.getMonthValue() + "/" + day.getDayOfMonth());
            point.setUploadCount(uploads.getOrDefault(key, 0L));
            point.setAccessCount(accesses.getOrDefault(key, 0L));
            points.add(point);
        }
        return points;
    }

    /** 操作类型分布：固定六类都返回，合计与「今日操作流水」一致 */
    private List<OperationTypeCountVo> operationTypes(LocalDateTime todayStart, LocalDateTime tomorrowStart) {
        Map<String, Long> counts = new LinkedHashMap<>();
        dashboardMapper.countOperLogsByType(todayStart, tomorrowStart)
                .forEach(item -> counts.put(item.getLabel(), item.getCount()));
        List<OperationTypeCountVo> result = new ArrayList<>();
        for (String label : OPERATION_TYPE_LABELS) {
            OperationTypeCountVo vo = new OperationTypeCountVo();
            vo.setLabel(label);
            vo.setCount(counts.getOrDefault(label, 0L));
            result.add(vo);
        }
        return result;
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    /** 环比百分比：上期为 0 而本期有值记 +100%，两期都为 0 记 0% */
    private int changePercent(long current, long previous) {
        if (previous == 0) {
            return current > 0 ? 100 : 0;
        }
        return (int) Math.round((current - previous) * 100.0 / previous);
    }

    /** 按天分组的查询结果求和（用于"今天一个数、昨天一个数"这类比较） */
    private long sumCounts(List<Map<String, Object>> rows) {
        long total = 0;
        for (Map<String, Object> row : rows) {
            Object value = row.get("total");
            if (value instanceof Number number) {
                total += number.longValue();
            }
        }
        return total;
    }

    /** 按天分组的查询结果转成 map（key = yyyy-MM-dd） */
    private Map<String, Long> toDayMap(List<Map<String, Object>> rows) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            Object day = row.get("day");
            Object total = row.get("total");
            if (day != null && total instanceof Number number) {
                map.put(day.toString(), number.longValue());
            }
        }
        return map;
    }
}
