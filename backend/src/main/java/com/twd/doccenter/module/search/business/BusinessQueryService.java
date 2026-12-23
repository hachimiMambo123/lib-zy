package com.twd.doccenter.module.search.business;

import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.constant.ApprovalTaskStatus;
import com.twd.doccenter.module.document.dto.DocumentQuery;
import com.twd.doccenter.module.document.service.DocumentService;
import com.twd.doccenter.module.document.vo.DocumentVo;
import com.twd.doccenter.module.workflow.dto.WorkflowTaskQuery;
import com.twd.doccenter.module.workflow.service.ApprovalQueryService;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskVo;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class BusinessQueryService {
    private final ApprovalQueryService approvals;
    private final DocumentService documents;

    public BusinessQueryResultVo query(String question, LoginUser user) {
        String q = question == null ? "" : question.trim().toLowerCase(Locale.ROOT);
        if (q.isBlank()) return unsupported();
        LocalDateTime since = (q.contains("最近一个月") || q.contains("近一个月") || q.contains("近30天"))
                ? LocalDate.now().minusMonths(1).atStartOfDay() : null;
        if (q.contains("驳回") || q.contains("拒绝")) {
            return approvalResult("REJECTED", "被驳回的审批", ApprovalTaskStatus.REJECTED, since, user);
        }
        if (q.contains("待审批") || q.contains("待审核") || q.contains("待处理")) {
            return approvalResult("PENDING", "待处理的审批", ApprovalTaskStatus.PENDING, since, user);
        }
        Integer status = null;
        String label = null;
        if (q.contains("已发布")) { status = 3; label = "已发布文档"; }
        else if (q.contains("已作废") || q.contains("作废")) { status = 4; label = "已作废文档"; }
        else if (q.contains("已归档") || q.contains("归档")) { status = 5; label = "已归档文档"; }
        if (status != null) return documentResult(status, label, user);
        return unsupported();
    }

    private BusinessQueryResultVo approvalResult(String intent, String label, int taskStatus, LocalDateTime since, LoginUser user) {
        WorkflowTaskQuery query = new WorkflowTaskQuery();
        query.setPageNum(1); query.setPageSize(50); query.setTaskStatus(taskStatus); query.setFinishedFrom(since);
        var page = approvals.page(query, user);
        List<BusinessQueryRow> rows = new ArrayList<>();
        for (WorkflowTaskVo item : page.getRecords()) {
            BusinessQueryRow row = new BusinessQueryRow();
            row.setType("APPROVAL"); row.setDocumentId(item.getDocumentId()); row.setDocumentNo(item.getDocNo());
            row.setDocumentName(item.getDocName()); row.setVersionNo(item.getVersionNo()); row.setStatus(taskStatus == 3 ? "已驳回" : "待处理");
            row.setTime(taskStatus == 3 ? item.getFinishedAt() : item.getAssignedAt()); row.setDetail(item.getBusinessTitle()); rows.add(row);
        }
        return new BusinessQueryResultVo(intent, label + "共 " + page.getTotal() + " 条", true, rows);
    }

    private BusinessQueryResultVo documentResult(int status, String label, LoginUser user) {
        DocumentQuery query = new DocumentQuery(); query.setPageNum(1); query.setPageSize(50); query.setStatus(status);
        PageResult<DocumentVo> page = documents.page(query, user);
        List<BusinessQueryRow> rows = page.getRecords().stream().map(item -> {
            BusinessQueryRow row = new BusinessQueryRow(); row.setType("DOCUMENT"); row.setDocumentId(item.getId());
            row.setDocumentNo(item.getDocNo()); row.setDocumentName(item.getDocName()); row.setVersionNo(item.getLatestVersionNo());
            row.setStatus(label); row.setTime(item.getUpdatedAt()); row.setDetail(item.getCategoryName()); return row;
        }).toList();
        return new BusinessQueryResultVo("DOCUMENT_STATUS", label + "共 " + page.getTotal() + " 条", true, rows);
    }

    private BusinessQueryResultVo unsupported() {
        return new BusinessQueryResultVo("UNSUPPORTED", "暂支持：最近一个月被驳回的文档、待审批任务，以及按状态查询文档（已发布/已作废/已归档）。", false, List.of());
    }
}
