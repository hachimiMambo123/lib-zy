package com.twd.doccenter.module.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.constant.ApprovalActionSource;
import com.twd.doccenter.common.constant.ApprovalActionType;
import com.twd.doccenter.common.constant.ApprovalInstanceStatus;
import com.twd.doccenter.common.constant.ApprovalMode;
import com.twd.doccenter.common.constant.ApprovalOperatorType;
import com.twd.doccenter.common.constant.ApprovalProviderType;
import com.twd.doccenter.common.constant.ApprovalSubmitStatus;
import com.twd.doccenter.common.constant.ApprovalTaskStatus;
import com.twd.doccenter.common.constant.BusinessRecordStatus;
import com.twd.doccenter.common.constant.ChangeType;
import com.twd.doccenter.common.constant.DocStatus;
import com.twd.doccenter.common.constant.DocVersionApprovalStatus;
import com.twd.doccenter.common.constant.DocVersionStatus;
import com.twd.doccenter.common.constant.FileUploadStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.constant.WorkflowBusinessType;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.DocChangeLogService;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.entity.DocVersion;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.document.mapper.DocDocumentMapper;
import com.twd.doccenter.module.document.mapper.DocVersionMapper;
import com.twd.doccenter.module.document.service.DocumentAccessService;
import com.twd.doccenter.module.document.service.DocumentExtService;
import com.twd.doccenter.module.document.service.DocumentService;
import com.twd.doccenter.module.document.service.DocumentVersionService;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.mapper.SysDeptMapper;
import com.twd.doccenter.module.workflow.dto.ApprovalGlobalConfig;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalInstance;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalLog;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalTask;
import com.twd.doccenter.module.workflow.entity.WorkflowBusinessRecord;
import com.twd.doccenter.module.workflow.mapper.WorkflowApprovalInstanceMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowApprovalLogMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowApprovalTaskMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowBusinessRecordMapper;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 审批写路径：提交审核、审批通过、审批驳回（需求 M07-001 的发起、M07-002 的任务处理）。
 *
 * <p>四条实现要点：
 * <ol>
 *   <li><b>状态流转穷举并闭环</b>——版本：草稿/已驳回 --提交--> 待审核 --通过--> 草稿（已审待发布）
 *       或直接已发布（配置了通过后自动发布）/ --驳回--> 已驳回；文档：草稿 --提交--> 待审核，
 *       审批结束回到草稿（没有生效版本时）或保持已发布（已发布文档的修订不影响在用的版本）；</li>
 *   <li><b>同一版本同时只允许一个进行中的审核</b>——先查一次给出友好提示，真正兜底的是
 *       数据库唯一索引 {@code uk_wf_business_record_active}，插入冲突按"已有进行中的审核"处理；</li>
 *   <li><b>草稿版本由谁提交</b>——取权限规则里的"上传版本"动作（规则说明原文就是
 *       "上传、提交审批和回滚版本"）；<b>由谁审核</b>——取"可审核"动作，超管恒可审；</li>
 *   <li><b>每一步都写 {@code wf_approval_log}</b>，前后状态取实例状态字典且不留空；
 *       跨表写入同一个事务，失败整体回滚。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApprovalService {

    private static final String BIZ_SUBMIT = "APPROVAL_SUBMIT";
    private static final String BIZ_APPROVE = "APPROVAL_APPROVE";
    private static final String BIZ_REJECT = "APPROVAL_REJECT";

    /** 审批节点（本地审核只有一个审批节点） */
    private static final String NODE_CODE = "APPROVAL";
    private static final String NODE_NAME = "审批";
    private static final String NODE_TYPE = "APPROVAL";

    /** 候选审核人摘要展示的上限（列宽 1000 字符，超出只保留前若干个） */
    private static final int APPROVER_DISPLAY_LIMIT = 20;

    private static final DateTimeFormatter INSTANCE_NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final DocDocumentMapper documentMapper;
    private final DocVersionMapper versionMapper;
    private final DocCategoryMapper categoryMapper;
    private final SysDeptMapper sysDeptMapper;
    private final DocumentService documentService;
    private final DocumentVersionService documentVersionService;
    private final DocumentAccessService documentAccessService;
    private final DocumentExtService documentExtService;
    private final WorkflowBusinessRecordMapper businessRecordMapper;
    private final WorkflowApprovalInstanceMapper approvalInstanceMapper;
    private final WorkflowApprovalTaskMapper approvalTaskMapper;
    private final WorkflowApprovalLogMapper approvalLogMapper;
    private final ApprovalConfigProvider approvalConfigProvider;
    private final DocChangeLogService docChangeLogService;
    private final OperLogService operLogService;
    private final ObjectMapper objectMapper;

    /**
     * 提交审核：把某个草稿（或已驳回）版本送审。
     *
     * @param applyReason 申请说明，可为空
     * @return 业务审核主记录ID
     */
    @Transactional
    public Long submitApproval(Long documentId, Long versionId, String applyReason,
                               LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = documentService.requireVisibleDocument(documentId, user);
        documentService.requireAction(document, user, DocumentAccessVo::getCanUploadVersion,
                "没有提交该文档版本审核的权限");

        if (Objects.equals(document.getStatus(), DocStatus.VOIDED)
                || Objects.equals(document.getStatus(), DocStatus.ARCHIVED)) {
            fail(BIZ_SUBMIT, documentId, user,
                    "已作废或已归档的文档不能提交审核，请先重新启用", httpRequest);
        }

        DocVersion version = requireVersion(documentId, versionId);

        // 先看有没有进行中的审核：重复点击"提交审核"时，这个原因比其他校验更贴切
        WorkflowBusinessRecord active = findActiveRecord(versionId);
        if (active != null) {
            fail(BIZ_SUBMIT, versionId, user, "该版本已有进行中的审核，请等待处理结果后再操作", httpRequest);
        }

        ApprovalGlobalConfig config = approvalConfigProvider.current();
        requireApprovalUsable(config, versionId, user, httpRequest);

        if (!Objects.equals(version.getStatus(), DocVersionStatus.DRAFT)
                && !Objects.equals(version.getStatus(), DocVersionStatus.REJECTED)) {
            fail(BIZ_SUBMIT, versionId, user,
                    "只有草稿或已驳回的版本才能提交审核，当前状态：" + versionStatusText(version.getStatus()),
                    httpRequest);
        }
        if (!Objects.equals(version.getFileUploadStatus(), FileUploadStatus.SUCCESS) || version.getFileId() == null) {
            fail(BIZ_SUBMIT, versionId, user, "该版本的文件尚未上传成功，不能提交审核", httpRequest);
        }
        // 必填扩展字段在保存文档时允许先空着，送审前必须补齐（需求 M04-009）
        String missingField = documentExtService.firstMissingRequiredField(document);
        if (missingField != null) {
            fail(BIZ_SUBMIT, versionId, user,
                    "扩展字段「" + missingField + "」为必填项，请在文档详情里补齐后再提交审核", httpRequest);
        }
        if (Objects.equals(version.getStatus(), DocVersionStatus.REJECTED) && !config.allowResubmitAfterReject()) {
            fail(BIZ_SUBMIT, versionId, user,
                    "审批配置不允许驳回后重新提交，请联系管理员调整「审批全局配置」", httpRequest);
        }

        LocalDateTime now = LocalDateTime.now();
        List<SysUser> candidates = documentAccessService.resolveApproveCandidates(document);
        String reason = trimToNull(applyReason);

        WorkflowBusinessRecord record = new WorkflowBusinessRecord();
        record.setBusinessType(WorkflowBusinessType.DOC_VERSION_PUBLISH);
        record.setBusinessId(versionId);
        record.setBusinessNo(document.getDocNo());
        record.setBusinessTitle(document.getDocName() + " " + version.getVersionNo());
        record.setApprovalEnabled(config.approvalEnabled() ? 1 : 0);
        record.setApprovalMode(ApprovalMode.LOCAL);
        record.setProviderType(ApprovalProviderType.LOCAL);
        record.setStatus(BusinessRecordStatus.IN_PROGRESS);
        record.setApplyReason(reason);
        record.setFormDataText(formSnapshot(document, version));
        record.setConfigSnapshotText(configSnapshot(config));
        record.setCreatedBy(user.getUserId());
        record.setCreatedName(displayName(user));
        record.setUpdatedBy(user.getUserId());
        record.setUpdatedName(displayName(user));
        record.setVersion(0L);
        try {
            businessRecordMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            // 唯一索引 uk_wf_business_record_active 兜底：同一版本同时只允许一条进行中的审核
            log.warn("提交审核撞上进行中审核的唯一索引 docId={} versionId={} 操作人={}",
                    documentId, versionId, user.getUsername());
            throw activeApprovalExists(versionId, user, httpRequest);
        }

        WorkflowApprovalInstance instance = new WorkflowApprovalInstance();
        instance.setBusinessRecordId(record.getId());
        instance.setInstanceNo(nextInstanceNo());
        instance.setRequestId(UUID.randomUUID().toString().replace("-", ""));
        instance.setApprovalMode(ApprovalMode.LOCAL);
        instance.setProviderType(ApprovalProviderType.LOCAL);
        instance.setStatus(ApprovalInstanceStatus.IN_PROGRESS);
        instance.setSubmitStatus(ApprovalSubmitStatus.SUCCESS);
        instance.setStarterUserId(user.getUserId());
        instance.setStarterName(displayName(user));
        instance.setCurrentApproverIds(joinIds(candidates));
        instance.setCurrentApproverNames(joinNames(candidates));
        instance.setStartReason(reason);
        instance.setConfigSnapshotText(configSnapshot(config));
        instance.setStartedAt(now);
        instance.setVersion(0L);
        approvalInstanceMapper.insert(instance);

        WorkflowApprovalTask task = new WorkflowApprovalTask();
        task.setBusinessRecordId(record.getId());
        task.setApprovalInstanceId(instance.getId());
        task.setProviderType(ApprovalProviderType.LOCAL);
        task.setNodeCode(NODE_CODE);
        task.setNodeName(NODE_NAME);
        task.setNodeType(NODE_TYPE);
        task.setNodeOrder(1);
        task.setTaskStatus(ApprovalTaskStatus.PENDING);
        task.setAssignedAt(now);
        task.setVersion(0L);
        approvalTaskMapper.insert(task);

        WorkflowBusinessRecord recordUpdate = new WorkflowBusinessRecord();
        recordUpdate.setId(record.getId());
        recordUpdate.setCurrentInstanceId(instance.getId());
        recordUpdate.setLatestInstanceId(instance.getId());
        recordUpdate.setUpdatedBy(user.getUserId());
        recordUpdate.setUpdatedName(displayName(user));
        recordUpdate.setVersion(record.getVersion());
        if (businessRecordMapper.updateById(recordUpdate) != 1) {
            throw new BizException("提交审核失败，请刷新后重试");
        }

        // 日志的"前状态"取实例建立时的状态（待提交）：提交这一步把实例从待提交推进到审核中
        writeLog(record.getId(), instance.getId(), task.getId(), ApprovalActionType.SUBMIT,
                ApprovalInstanceStatus.PENDING_SUBMIT, ApprovalInstanceStatus.IN_PROGRESS,
                "SUCCESS", reason, user, ApprovalActionSource.MANUAL);

        changeVersionStatus(version, DocVersionStatus.PENDING_APPROVAL,
                DocVersionApprovalStatus.PENDING, user, BIZ_SUBMIT, versionId, httpRequest);
        if (Objects.equals(document.getStatus(), DocStatus.DRAFT)) {
            changeDocumentStatus(document, DocStatus.PENDING_APPROVAL, user, BIZ_SUBMIT, documentId, httpRequest);
        }

        docChangeLogService.record(documentId, versionId, ChangeType.SUBMIT_APPROVAL,
                "{\"status\":\"DRAFT_OR_REJECTED\"}",
                "{\"status\":\"PENDING_APPROVAL\",\"versionNo\":\"" + version.getVersionNo() + "\"}",
                "提交审核：版本 " + version.getVersionNo()
                        + (reason == null ? "" : "，申请说明：" + reason), user);
        operLogService.recordSuccess(OperModule.WORKFLOW, BIZ_SUBMIT, record.getId(),
                user.getUserId(), user.getRealName(), httpRequest);
        log.info("提交审核 docId={} versionId={} recordId={} 操作人={}",
                documentId, versionId, record.getId(), user.getUsername());
        return record.getId();
    }

    /** 审批通过（需求 M07-002） */
    @Transactional
    public void approve(Long taskId, String comment, LoginUser user, HttpServletRequest httpRequest) {
        handle(taskId, true, comment, user, httpRequest);
    }

    /** 审批驳回（需求 M07-002；驳回必须填写审批意见） */
    @Transactional
    public void reject(Long taskId, String comment, LoginUser user, HttpServletRequest httpRequest) {
        handle(taskId, false, comment, user, httpRequest);
    }

    /* ------------------------------ 处理流程 ------------------------------ */

    /**
     * 通过 / 驳回的公共流程。
     *
     * <p>检查顺序：任务存在 → 任务是待处理 → 审批与单据都还在进行中 → 当前用户对该文档有审核动作 →
     * （驳回时）意见非空。任何一步不通过都不会写任何数据。
     */
    private void handle(Long taskId, boolean pass, String comment, LoginUser user, HttpServletRequest httpRequest) {
        String bizType = pass ? BIZ_APPROVE : BIZ_REJECT;
        WorkflowApprovalTask task = taskId == null ? null : approvalTaskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException("审批任务不存在，请刷新后重试");
        }
        if (!Objects.equals(task.getTaskStatus(), ApprovalTaskStatus.PENDING)) {
            fail(bizType, taskId, user,
                    "该任务已处理（" + taskStatusText(task.getTaskStatus()) + "），请刷新后查看最新结果", httpRequest);
        }

        WorkflowBusinessRecord record = businessRecordMapper.selectById(task.getBusinessRecordId());
        WorkflowApprovalInstance instance = approvalInstanceMapper.selectById(task.getApprovalInstanceId());
        if (record == null || instance == null) {
            fail(bizType, taskId, user, "审批数据不完整，请联系管理员处理", httpRequest);
        }
        if (!Objects.equals(record.getStatus(), BusinessRecordStatus.IN_PROGRESS)
                || !Objects.equals(instance.getStatus(), ApprovalInstanceStatus.IN_PROGRESS)) {
            fail(bizType, taskId, user, "该审批已结束，请刷新后查看最新结果", httpRequest);
        }

        DocVersion version = versionMapper.selectById(record.getBusinessId());
        if (version == null) {
            fail(bizType, taskId, user, "该审批对应的版本已被删除，无法处理", httpRequest);
        }
        DocDocument document = documentMapper.selectById(version.getDocumentId());
        if (document == null) {
            fail(bizType, taskId, user, "该审批对应的文档已被删除，无法处理", httpRequest);
        }
        documentService.requireAction(document, user, DocumentAccessVo::getCanApprove,
                "没有审核该文档的权限");
        // 兜底：文档作废/归档时进行中的审核会被关闭，正常走不到这里；历史数据若出现这种组合，
        // 也不能靠审批把已作废文档的版本改回可用状态
        if (Objects.equals(document.getStatus(), DocStatus.VOIDED)
                || Objects.equals(document.getStatus(), DocStatus.ARCHIVED)) {
            fail(bizType, taskId, user, "该文档已作废或已归档，审批不能再处理", httpRequest);
        }

        String opinion = trimToNull(comment);
        if (!pass && opinion == null) {
            fail(bizType, taskId, user, "驳回必须填写审批意见", httpRequest);
        }

        LocalDateTime now = LocalDateTime.now();
        int taskStatus = pass ? ApprovalTaskStatus.APPROVED : ApprovalTaskStatus.REJECTED;
        int instanceStatus = pass ? ApprovalInstanceStatus.APPROVED : ApprovalInstanceStatus.REJECTED;
        int recordStatus = pass ? BusinessRecordStatus.APPROVED : BusinessRecordStatus.REJECTED;
        String actionResult = pass ? "PASS" : "REJECT";
        String summary = pass ? "审批通过" : "审批驳回：" + opinion;
        if (opinion != null && pass) {
            summary = "审批通过：" + opinion;
        }

        WorkflowApprovalTask taskUpdate = new WorkflowApprovalTask();
        taskUpdate.setId(task.getId());
        taskUpdate.setTaskStatus(taskStatus);
        taskUpdate.setActionResult(actionResult);
        taskUpdate.setCommentText(opinion);
        taskUpdate.setApproverUserId(user.getUserId());
        taskUpdate.setApproverName(displayName(user));
        taskUpdate.setFinishedAt(now);
        taskUpdate.setVersion(task.getVersion());
        if (approvalTaskMapper.updateById(taskUpdate) != 1) {
            fail(bizType, taskId, user, "该任务已被他人处理，请刷新后重试", httpRequest);
        }

        WorkflowApprovalInstance instanceUpdate = new WorkflowApprovalInstance();
        instanceUpdate.setId(instance.getId());
        instanceUpdate.setStatus(instanceStatus);
        instanceUpdate.setFinalApproverId(user.getUserId());
        instanceUpdate.setFinalApproverName(displayName(user));
        instanceUpdate.setApprovalComment(opinion);
        instanceUpdate.setFinishedAt(now);
        instanceUpdate.setVersion(instance.getVersion());
        if (approvalInstanceMapper.updateById(instanceUpdate) != 1) {
            fail(bizType, taskId, user, "该审批已被他人处理，请刷新后重试", httpRequest);
        }

        // current_instance_id 要清空（审批已结束），updateById 不写 null 字段，因此用 wrapper 显式置空；
        // 版本号带在条件里，配合 version = version + 1 一起做乐观锁
        int recordRows = businessRecordMapper.update(null, Wrappers.<WorkflowBusinessRecord>lambdaUpdate()
                .eq(WorkflowBusinessRecord::getId, record.getId())
                .eq(WorkflowBusinessRecord::getVersion, record.getVersion())
                .set(WorkflowBusinessRecord::getStatus, recordStatus)
                .set(WorkflowBusinessRecord::getResultSummary, summary)
                .set(WorkflowBusinessRecord::getCurrentInstanceId, null)
                .set(pass, WorkflowBusinessRecord::getApprovedAt, now)
                .set(!pass, WorkflowBusinessRecord::getRejectedAt, now)
                .set(WorkflowBusinessRecord::getUpdatedBy, user.getUserId())
                .set(WorkflowBusinessRecord::getUpdatedName, displayName(user))
                .setSql("version = version + 1"));
        if (recordRows != 1) {
            fail(bizType, taskId, user, "该审批已被他人处理，请刷新后重试", httpRequest);
        }

        writeLog(record.getId(), instance.getId(), task.getId(),
                pass ? ApprovalActionType.APPROVE : ApprovalActionType.REJECT,
                ApprovalInstanceStatus.IN_PROGRESS, instanceStatus,
                actionResult, opinion, user, ApprovalActionSource.MANUAL);

        ApprovalGlobalConfig config = approvalConfigProvider.current();
        if (pass && config.autoPublishAfterApproved()) {
            // 通过即发布：状态写入交给版本模块，保证"同一文档只有一条当前版本"的规则只有一处实现
            documentVersionService.publishByApproval(document, version, user);
            docChangeLogService.record(document.getId(), version.getId(), ChangeType.PUBLISH,
                    "{\"versionNo\":\"" + version.getVersionNo() + "\"}",
                    "{\"versionNo\":\"" + version.getVersionNo() + "\",\"status\":\"PUBLISHED\"}",
                    "审批通过后自动发布版本：" + version.getVersionNo(), user);
        } else {
            changeVersionStatus(version,
                    pass ? DocVersionStatus.DRAFT : DocVersionStatus.REJECTED,
                    pass ? DocVersionApprovalStatus.APPROVED : DocVersionApprovalStatus.REJECTED,
                    user, bizType, taskId, httpRequest);
            if (Objects.equals(document.getStatus(), DocStatus.PENDING_APPROVAL)) {
                changeDocumentStatus(document, DocStatus.DRAFT, user, bizType, taskId, httpRequest);
            }
        }

        docChangeLogService.record(document.getId(), version.getId(),
                pass ? ChangeType.APPROVE : ChangeType.REJECT,
                "{\"versionNo\":\"" + version.getVersionNo() + "\",\"status\":\"PENDING_APPROVAL\"}",
                "{\"versionNo\":\"" + version.getVersionNo() + "\",\"approvalStatus\":\""
                        + (pass ? "APPROVED" : "REJECTED") + "\"}",
                summary + "（版本 " + version.getVersionNo() + "）", user);
        operLogService.recordSuccess(OperModule.WORKFLOW, bizType, task.getId(),
                user.getUserId(), user.getRealName(), httpRequest);
        log.info("审批处理 taskId={} pass={} docId={} versionId={} 操作人={}",
                task.getId(), pass, document.getId(), version.getId(), user.getUsername());
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    /** 审批功能是否可用：开关关闭、外部审批平台、免审直发三种情况都明确拒绝并说清原因 */
    private void requireApprovalUsable(ApprovalGlobalConfig config, Long versionId,
                                       LoginUser user, HttpServletRequest httpRequest) {
        if (!config.approvalEnabled()) {
            fail(BIZ_SUBMIT, versionId, user,
                    "审批功能已关闭，请在系统配置里开启「审批全局配置」的审批开关", httpRequest);
        }
        if (Objects.equals(config.getApprovalMode(), ApprovalMode.EXTERNAL_PLATFORM)) {
            fail(BIZ_SUBMIT, versionId, user,
                    "当前审批模式为外部审批平台，本期只支持本地审核", httpRequest);
        }
        if (Objects.equals(config.getApprovalMode(), ApprovalMode.AUTO_PUBLISH)) {
            fail(BIZ_SUBMIT, versionId, user,
                    "当前审批模式为免审直发，不需要提交审核，请直接发布版本", httpRequest);
        }
    }

    /** 该版本是否已有进行中的审核（状态 1 待发起 / 2 审核中） */
    private WorkflowBusinessRecord findActiveRecord(Long versionId) {
        return businessRecordMapper.selectOne(Wrappers.<WorkflowBusinessRecord>lambdaQuery()
                .eq(WorkflowBusinessRecord::getBusinessType, WorkflowBusinessType.DOC_VERSION_PUBLISH)
                .eq(WorkflowBusinessRecord::getBusinessId, versionId)
                .in(WorkflowBusinessRecord::getStatus,
                        BusinessRecordStatus.PENDING_START, BusinessRecordStatus.IN_PROGRESS)
                .orderByDesc(WorkflowBusinessRecord::getId)
                .last("LIMIT 1"));
    }

    private DocVersion requireVersion(Long documentId, Long versionId) {
        DocVersion version = versionId == null ? null : versionMapper.selectById(versionId);
        if (version == null || !Objects.equals(version.getDocumentId(), documentId)) {
            throw new BizException("版本不存在或不属于当前文档，请刷新后重试");
        }
        return version;
    }

    /** 版本状态 + 审批状态一起改：两者共同说明"这份文件走到哪一步了" */
    private void changeVersionStatus(DocVersion version, int status, int approvalStatus, LoginUser user,
                                     String bizType, Long bizId, HttpServletRequest httpRequest) {
        DocVersion update = new DocVersion();
        update.setId(version.getId());
        update.setStatus(status);
        update.setApprovalStatus(approvalStatus);
        update.setUpdatedBy(user.getUserId());
        if (versionMapper.updateById(update) != 1) {
            fail(bizType, bizId, user, "版本状态更新失败，请刷新后重试", httpRequest);
        }
    }

    /** 文档状态更新：带乐观锁版本号，影响行数为 0 说明文档被并发改过 */
    private void changeDocumentStatus(DocDocument document, int status, LoginUser user,
                                      String bizType, Long bizId, HttpServletRequest httpRequest) {
        int rows = documentMapper.update(null, Wrappers.<DocDocument>lambdaUpdate()
                .eq(DocDocument::getId, document.getId())
                .eq(DocDocument::getVersion, document.getVersion())
                .set(DocDocument::getStatus, status)
                .set(DocDocument::getUpdatedBy, user.getUserId())
                .setSql("version = version + 1"));
        if (rows != 1) {
            fail(bizType, bizId, user, "该文档已被他人修改，请刷新后重试", httpRequest);
        }
    }

    /** 写一条审核动作日志：前后状态取实例状态字典，都不留空 */
    private void writeLog(Long recordId, Long instanceId, Long taskId, String actionType,
                          int beforeStatus, int afterStatus, String actionResult, String comment,
                          LoginUser operator, int actionSource) {
        try {
            WorkflowApprovalLog approvalLog = new WorkflowApprovalLog();
            approvalLog.setBusinessRecordId(recordId);
            approvalLog.setApprovalInstanceId(instanceId);
            approvalLog.setApprovalTaskId(taskId);
            approvalLog.setActionType(actionType);
            approvalLog.setActionSource(actionSource);
            approvalLog.setOperatorType(ApprovalOperatorType.USER);
            approvalLog.setOperatorUserId(operator.getUserId());
            approvalLog.setOperatorName(displayName(operator));
            approvalLog.setBeforeStatus(String.valueOf(beforeStatus));
            approvalLog.setAfterStatus(String.valueOf(afterStatus));
            approvalLog.setActionResult(actionResult);
            approvalLog.setCommentText(comment);
            approvalLogMapper.insert(approvalLog);
        } catch (Exception ex) {
            // 与其它审计写入一致：日志写不进去只记 WARN，不把已经完成的审批动作回滚掉
            log.warn("审核动作日志写入失败 recordId={} actionType={} 原因={}", recordId, actionType, ex.getMessage());
        }
    }

    /** 业务表单快照：把"提交时这一版是什么"固化下来，事后文档改了也说得清当时审的是什么 */
    private String formSnapshot(DocDocument document, DocVersion version) {
        CategoryAndDept names = resolveNames(document);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("documentId", document.getId());
        map.put("docNo", document.getDocNo());
        map.put("docName", document.getDocName());
        map.put("categoryId", document.getCategoryId());
        map.put("categoryName", names.categoryName());
        map.put("deptId", document.getDeptId());
        map.put("deptName", names.deptName());
        map.put("ownerUserId", document.getOwnerUserId());
        map.put("versionId", version.getId());
        map.put("versionNo", version.getVersionNo());
        map.put("changeSummary", version.getChangeSummary());
        return toJson(map);
    }

    private String configSnapshot(ApprovalGlobalConfig config) {
        if (config.getRawJson() != null) {
            return config.getRawJson();
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("approvalEnabled", config.getApprovalEnabled());
        map.put("approvalMode", config.getApprovalMode());
        map.put("providerType", config.getProviderType());
        map.put("autoPublishAfterApproved", config.getAutoPublishAfterApproved());
        map.put("allowResubmitAfterReject", config.getAllowResubmitAfterReject());
        return toJson(map);
    }

    private String toJson(Map<String, Object> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception ex) {
            log.warn("审批快照序列化失败：{}", ex.getMessage());
            return null;
        }
    }

    private CategoryAndDept resolveNames(DocDocument document) {
        String categoryName = null;
        if (document.getCategoryId() != null) {
            DocCategory category = categoryMapper.selectById(document.getCategoryId());
            categoryName = category == null ? null : category.getCategoryName();
        }
        String deptName = null;
        if (document.getDeptId() != null) {
            SysDept dept = sysDeptMapper.selectById(document.getDeptId());
            deptName = dept == null ? null : dept.getDeptName();
        }
        return new CategoryAndDept(categoryName, deptName);
    }

    private String joinIds(List<SysUser> candidates) {
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.stream().limit(APPROVER_DISPLAY_LIMIT)
                .map(user -> String.valueOf(user.getId()))
                .collect(Collectors.joining(","));
    }

    private String joinNames(List<SysUser> candidates) {
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.stream().limit(APPROVER_DISPLAY_LIMIT)
                .map(user -> user.getRealName() == null ? user.getUsername() : user.getRealName())
                .collect(Collectors.joining("、"));
    }

    /** 实例编号：AP + 时间戳 + 6 位随机串，保证唯一且在界面上看得出提交时间 */
    private String nextInstanceNo() {
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "AP" + LocalDateTime.now().format(INSTANCE_NO_FORMAT) + random;
    }

    private String displayName(LoginUser user) {
        return user.getRealName() == null ? user.getUsername() : user.getRealName();
    }

    private String versionStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case DocVersionStatus.DRAFT -> "草稿";
            case DocVersionStatus.PENDING_APPROVAL -> "待审核";
            case DocVersionStatus.PUBLISHED -> "已发布";
            case DocVersionStatus.REJECTED -> "已驳回";
            case DocVersionStatus.VOIDED -> "已作废";
            default -> "未知";
        };
    }

    private String taskStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case ApprovalTaskStatus.PENDING -> "待处理";
            case ApprovalTaskStatus.APPROVED -> "已通过";
            case ApprovalTaskStatus.REJECTED -> "已驳回";
            case ApprovalTaskStatus.TRANSFERRED -> "已转交";
            case ApprovalTaskStatus.RECALLED -> "已撤回";
            case ApprovalTaskStatus.CANCELED -> "已取消";
            case ApprovalTaskStatus.SKIPPED -> "已跳过";
            default -> "其它状态";
        };
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message,
                      HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.WORKFLOW, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    /** 唯一索引冲突时的固定提示（先记失败日志，再把异常交给调用方抛出） */
    private BizException activeApprovalExists(Long versionId, LoginUser operator, HttpServletRequest httpRequest) {
        String message = "该版本已有进行中的审核，请等待处理结果后再操作";
        operLogService.recordFailure(OperModule.WORKFLOW, BIZ_SUBMIT, versionId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        return new BizException(message);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /** 分类名与部门名的组合（只为减少一次快照方法里的重复查询） */
    private record CategoryAndDept(String categoryName, String deptName) {
    }
}
