package com.twd.doccenter.module.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.ApprovalActionSource;
import com.twd.doccenter.common.constant.ApprovalActionType;
import com.twd.doccenter.common.constant.ApprovalInstanceStatus;
import com.twd.doccenter.common.constant.ApprovalOperatorType;
import com.twd.doccenter.common.constant.ApprovalTaskStatus;
import com.twd.doccenter.common.constant.BusinessRecordStatus;
import com.twd.doccenter.common.constant.ChangeType;
import com.twd.doccenter.common.constant.DocVersionApprovalStatus;
import com.twd.doccenter.common.constant.DocVersionStatus;
import com.twd.doccenter.common.constant.WorkflowBusinessType;
import com.twd.doccenter.module.audit.service.DocChangeLogService;
import com.twd.doccenter.module.document.entity.DocVersion;
import com.twd.doccenter.module.document.mapper.DocVersionMapper;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalInstance;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalLog;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalTask;
import com.twd.doccenter.module.workflow.entity.WorkflowBusinessRecord;
import com.twd.doccenter.module.workflow.mapper.WorkflowApprovalInstanceMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowApprovalLogMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowApprovalTaskMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowBusinessRecordMapper;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 关闭进行中的审核（文档作废 / 归档时由文档模块调用）。
 *
 * <p>为什么必须有这一步：文档作废或归档后，它名下版本上的审批已经没有意义。
 * 不关掉会出现两种难看的结果——审核人还能点"通过"，把已作废文档的版本改回草稿；
 * 或者"通过后自动发布"直接失败，任务永远挂在待处理上出不来。
 *
 * <p>关闭的写法：业务单 {@code 6 已关闭}、实例 {@code 7 已关闭}、待处理任务 {@code 6 已取消}，
 * 并写一条 {@code CLOSE} 流转日志（前后状态 审核中 → 已关闭）。日志只插入不修改，
 * 已完成的审批不受影响。
 *
 * <p>本类只依赖 mapper，不依赖文档模块的 service，因此文档模块可以安全地反向调用它，
 * 不形成循环依赖；调用方的事务里执行，作废与关闭一起提交、一起回滚。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApprovalCloseService {

    private final DocVersionMapper versionMapper;
    private final WorkflowBusinessRecordMapper businessRecordMapper;
    private final WorkflowApprovalInstanceMapper approvalInstanceMapper;
    private final WorkflowApprovalTaskMapper approvalTaskMapper;
    private final WorkflowApprovalLogMapper approvalLogMapper;
    private final DocChangeLogService docChangeLogService;

    /**
     * 关闭某份文档名下所有进行中的审核。
     *
     * <p>三件事一起做：<b>审核</b>关闭（单据 / 实例 / 任务）、<b>版本</b>从"待审核"退回"草稿"
     * （审批没了，版本不能一直停在待审核上——那样既不能重新送审也不能发布）、
     * <b>留痕</b>（审核流转日志 CLOSE + 文档变更日志 UPDATE_META）。
     *
     * @param reason 关闭原因，会写进业务单的结果摘要、流转日志与变更日志（如"文档已作废"）
     */
    @Transactional
    public void closeActiveApprovalsOfDocument(Long documentId, String reason, LoginUser operator) {
        List<DocVersion> versions = versionMapper.selectList(Wrappers.<DocVersion>lambdaQuery()
                .eq(DocVersion::getDocumentId, documentId));
        if (versions.isEmpty()) {
            return;
        }
        List<Long> versionIds = versions.stream().map(DocVersion::getId).toList();

        List<WorkflowBusinessRecord> records = businessRecordMapper.selectList(
                Wrappers.<WorkflowBusinessRecord>lambdaQuery()
                        .eq(WorkflowBusinessRecord::getBusinessType, WorkflowBusinessType.DOC_VERSION_PUBLISH)
                        .in(WorkflowBusinessRecord::getBusinessId, versionIds)
                        .in(WorkflowBusinessRecord::getStatus,
                                BusinessRecordStatus.PENDING_START, BusinessRecordStatus.IN_PROGRESS));
        if (records.isEmpty()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        String operatorName = operator.getRealName() == null ? operator.getUsername() : operator.getRealName();
        for (WorkflowBusinessRecord record : records) {
            List<WorkflowApprovalTask> tasks = approvalTaskMapper.selectList(
                    Wrappers.<WorkflowApprovalTask>lambdaQuery()
                            .eq(WorkflowApprovalTask::getBusinessRecordId, record.getId())
                            .eq(WorkflowApprovalTask::getTaskStatus, ApprovalTaskStatus.PENDING));
            for (WorkflowApprovalTask task : tasks) {
                WorkflowApprovalTask taskUpdate = new WorkflowApprovalTask();
                taskUpdate.setId(task.getId());
                taskUpdate.setTaskStatus(ApprovalTaskStatus.CANCELED);
                taskUpdate.setFinishedAt(now);
                taskUpdate.setVersion(task.getVersion());
                approvalTaskMapper.updateById(taskUpdate);
                writeCloseLog(record.getId(), task.getApprovalInstanceId(), task.getId(),
                        reason, operator, operatorName);
            }

            approvalInstanceMapper.update(null, Wrappers.<WorkflowApprovalInstance>lambdaUpdate()
                    .eq(WorkflowApprovalInstance::getId, record.getLatestInstanceId())
                    .set(WorkflowApprovalInstance::getStatus, ApprovalInstanceStatus.CLOSED)
                    .set(WorkflowApprovalInstance::getFinishedAt, now)
                    .set(WorkflowApprovalInstance::getApprovalComment, reason)
                    .setSql("version = version + 1"));

            businessRecordMapper.update(null, Wrappers.<WorkflowBusinessRecord>lambdaUpdate()
                    .eq(WorkflowBusinessRecord::getId, record.getId())
                    .eq(WorkflowBusinessRecord::getVersion, record.getVersion())
                    .set(WorkflowBusinessRecord::getStatus, BusinessRecordStatus.CLOSED)
                    .set(WorkflowBusinessRecord::getCurrentInstanceId, null)
                    .set(WorkflowBusinessRecord::getClosedAt, now)
                    .set(WorkflowBusinessRecord::getResultSummary, reason)
                    .set(WorkflowBusinessRecord::getUpdatedBy, operator.getUserId())
                    .set(WorkflowBusinessRecord::getUpdatedName, operatorName)
                    .setSql("version = version + 1"));

            releaseVersion(documentId, record.getBusinessId(), reason, operator);
            log.info("关闭进行中的审核 recordId={} 原因={} 操作人={}", record.getId(), reason, operator.getUsername());
        }
    }

    /** 版本从"待审核"退回"草稿"：审批已关闭，版本不能停在待审核上 */
    private void releaseVersion(Long documentId, Long versionId, String reason, LoginUser operator) {
        DocVersion version = versionMapper.selectById(versionId);
        if (version == null || !Objects.equals(version.getStatus(), DocVersionStatus.PENDING_APPROVAL)) {
            return;
        }
        versionMapper.update(null, Wrappers.<DocVersion>lambdaUpdate()
                .eq(DocVersion::getId, versionId)
                .set(DocVersion::getStatus, DocVersionStatus.DRAFT)
                .set(DocVersion::getApprovalStatus, DocVersionApprovalStatus.NOT_REQUIRED)
                .set(DocVersion::getUpdatedBy, operator.getUserId()));
        docChangeLogService.record(documentId, versionId, ChangeType.UPDATE_META,
                "{\"versionNo\":\"" + version.getVersionNo() + "\",\"status\":\"PENDING_APPROVAL\"}",
                "{\"versionNo\":\"" + version.getVersionNo() + "\",\"status\":\"DRAFT\"}",
                "版本 " + version.getVersionNo() + " 退回草稿（" + reason + "）", operator);
    }

    /** 关闭动作也留痕：动作类型 CLOSE、来源系统内部（由文档作废/归档触发）、前后状态 审核中 → 已关闭 */
    private void writeCloseLog(Long recordId, Long instanceId, Long taskId, String reason,
                               LoginUser operator, String operatorName) {
        try {
            WorkflowApprovalLog approvalLog = new WorkflowApprovalLog();
            approvalLog.setBusinessRecordId(recordId);
            approvalLog.setApprovalInstanceId(instanceId);
            approvalLog.setApprovalTaskId(taskId);
            approvalLog.setActionType(ApprovalActionType.CLOSE);
            approvalLog.setActionSource(ApprovalActionSource.SYSTEM);
            approvalLog.setOperatorType(ApprovalOperatorType.USER);
            approvalLog.setOperatorUserId(operator.getUserId());
            approvalLog.setOperatorName(operatorName);
            approvalLog.setBeforeStatus(String.valueOf(ApprovalInstanceStatus.IN_PROGRESS));
            approvalLog.setAfterStatus(String.valueOf(ApprovalInstanceStatus.CLOSED));
            approvalLog.setActionResult("SUCCESS");
            approvalLog.setCommentText(reason);
            approvalLogMapper.insert(approvalLog);
        } catch (Exception ex) {
            log.warn("审核关闭日志写入失败 recordId={} 原因={}", recordId, ex.getMessage());
        }
    }
}
