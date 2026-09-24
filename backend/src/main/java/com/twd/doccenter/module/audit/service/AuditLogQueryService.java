package com.twd.doccenter.module.audit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.common.web.ClientInfoUtils;
import com.twd.doccenter.module.audit.dto.DocAccessLogQuery;
import com.twd.doccenter.module.audit.dto.DocChangeLogQuery;
import com.twd.doccenter.module.audit.dto.LoginLogQuery;
import com.twd.doccenter.module.audit.dto.OperLogQuery;
import com.twd.doccenter.module.audit.mapper.DocAccessLogMapper;
import com.twd.doccenter.module.audit.mapper.DocChangeLogMapper;
import com.twd.doccenter.module.audit.mapper.SysLoginLogMapper;
import com.twd.doccenter.module.audit.mapper.SysOperLogMapper;
import com.twd.doccenter.module.audit.vo.DocAccessLogVo;
import com.twd.doccenter.module.audit.vo.DocChangeLogVo;
import com.twd.doccenter.module.audit.vo.LoginLogVo;
import com.twd.doccenter.module.audit.vo.OperLogVo;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import com.twd.doccenter.module.document.service.DocumentAccessService;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 四类日志的查询（需求 M08-001 ~ M08-006）。
 *
 * <p>三条口径：
 * <ol>
 *   <li><b>只读</b>：本类只有查询方法，没有任何更新或删除入口——日志表设计上就是只插入
 *       （AGENTS.md 第 11 节：日志与审计记录不得更新或删除）；</li>
 *   <li><b>时间范围按日期收</b>：开始日期取当天 00:00:00、结束日期取当天 23:59:59.999，
 *       页面上只需要选日期；结束日期早于开始日期直接拒绝并说明；</li>
 *   <li><b>文档类日志按文档可见性过滤</b>：访问日志与变更日志 join 文档并复用文档模块的可见性
 *       片段（部门数据范围 + 访问策略 + 权限规则），看不见的文档其日志也看不见；
 *       登录日志与操作日志是平台级审计，按权限标识把关、不按部门裁剪
 *       （与系统管理的口径一致，见 {@code docs/待办清单.md} 第三节）。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogQueryService {

    private final SysLoginLogMapper sysLoginLogMapper;
    private final SysOperLogMapper sysOperLogMapper;
    private final DocAccessLogMapper docAccessLogMapper;
    private final DocChangeLogMapper docChangeLogMapper;
    private final DocumentAccessService documentAccessService;

    /** 登录日志分页（需求 M08-001） */
    public PageResult<LoginLogVo> loginLogPage(LoginLogQuery query) {
        LocalDateTime begin = beginOf(query.getBeginDate(), query.getEndDate());
        LocalDateTime end = endOf(query.getBeginDate(), query.getEndDate());
        Page<LoginLogVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        IPage<LoginLogVo> result = sysLoginLogMapper.selectLoginLogPage(page, query, begin, end);
        // 「客户端」列由 User-Agent 解析而来（原始 UA 常上百字符，列表里直接铺开没法看）
        List<LoginLogVo> records = result.getRecords();
        records.forEach(record -> record.setClientText(ClientInfoUtils.clientText(record.getUserAgent())));
        return PageResult.of(result);
    }

    /** 操作日志分页（需求 M08-002、M08-003） */
    public PageResult<OperLogVo> operLogPage(OperLogQuery query) {
        LocalDateTime begin = beginOf(query.getBeginDate(), query.getEndDate());
        LocalDateTime end = endOf(query.getBeginDate(), query.getEndDate());
        Page<OperLogVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        return PageResult.of(sysOperLogMapper.selectOperLogPage(page, query, begin, end));
    }

    /** 文档访问日志分页（需求 M08-004） */
    public PageResult<DocAccessLogVo> accessLogPage(DocAccessLogQuery query, LoginUser user) {
        LocalDateTime begin = beginOf(query.getBeginDate(), query.getEndDate());
        LocalDateTime end = endOf(query.getBeginDate(), query.getEndDate());
        DocumentAccessFilter access = documentAccessService.buildFilter(user);
        Page<DocAccessLogVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        return PageResult.of(docAccessLogMapper.selectAccessLogPage(page, query, begin, end, access));
    }

    /** 文档变更日志分页（需求 M08-005、M08-006） */
    public PageResult<DocChangeLogVo> changeLogPage(DocChangeLogQuery query, LoginUser user) {
        LocalDateTime begin = beginOf(query.getBeginDate(), query.getEndDate());
        LocalDateTime end = endOf(query.getBeginDate(), query.getEndDate());
        DocumentAccessFilter access = documentAccessService.buildFilter(user);
        Page<DocChangeLogVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        return PageResult.of(docChangeLogMapper.selectChangeLogPage(page, query, begin, end, access));
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    /** 开始日期 → 当天 00:00:00；结束日期早于开始日期时明确拒绝 */
    private LocalDateTime beginOf(LocalDate beginDate, LocalDate endDate) {
        requireRange(beginDate, endDate);
        return beginDate == null ? null : beginDate.atStartOfDay();
    }

    /** 结束日期 → 当天 23:59:59.999（含当天，不写这一刻会把当天的记录漏掉） */
    private LocalDateTime endOf(LocalDate beginDate, LocalDate endDate) {
        requireRange(beginDate, endDate);
        return endDate == null ? null : endDate.atTime(23, 59, 59, 999_999_999);
    }

    private void requireRange(LocalDate beginDate, LocalDate endDate) {
        if (beginDate != null && endDate != null && endDate.isBefore(beginDate)) {
            throw new BizException("结束日期不能早于开始日期");
        }
    }
}
