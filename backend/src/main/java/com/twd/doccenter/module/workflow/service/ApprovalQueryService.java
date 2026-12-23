package com.twd.doccenter.module.workflow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.common.constant.ApprovalTaskStatus;
import com.twd.doccenter.common.constant.BusinessRecordStatus;
import com.twd.doccenter.common.constant.WorkflowBusinessType;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.mapper.DocDocumentMapper;
import com.twd.doccenter.module.document.service.DocumentAccessService;
import com.twd.doccenter.module.document.service.DocumentService;
import com.twd.doccenter.module.document.vo.DocumentVersionVo;
import com.twd.doccenter.module.document.mapper.DocVersionMapper;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.config.properties.AiReviewProperties;
import com.twd.doccenter.module.workflow.dto.WorkflowTaskQuery;
import com.twd.doccenter.module.workflow.entity.WorkflowApprovalTask;
import com.twd.doccenter.module.workflow.entity.WorkflowBusinessRecord;
import com.twd.doccenter.module.workflow.mapper.WorkflowApprovalLogMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowApprovalTaskMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowBusinessRecordMapper;
import com.twd.doccenter.module.workflow.mapper.WorkflowTaskMapper;
import com.twd.doccenter.module.workflow.vo.ApprovalFlowVo;
import com.twd.doccenter.module.workflow.vo.ApprovalVersionOptionVo;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskDetailVo;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskVo;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * 审批读路径：审批任务列表（M07-001）、任务详情（M07-002 的弹窗）、
 * 文档详情「审批流程」页签（M07-008 的流转记录展示）。
 *
 * <p>三处都带权限与数据范围过滤：
 * <ul>
 *   <li><b>任务列表</b>——"我发起的 / 我处理过的 / 轮到我处理的"，过滤在 SQL 里做（分页要求）；</li>
 *   <li><b>任务详情</b>——同一套过滤，看不见的任务按"不存在"处理，不泄露它的存在；
 *       另外算出 {@code canApprove} 告诉前端处理按钮该不该出现；</li>
 *   <li><b>审批流程</b>——先按文档可见性取文档，再按所选版本取流转节点。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApprovalQueryService {

    private final WorkflowTaskMapper workflowTaskMapper;
    private final WorkflowApprovalTaskMapper approvalTaskMapper;
    private final WorkflowBusinessRecordMapper businessRecordMapper;
    private final WorkflowApprovalLogMapper approvalLogMapper;
    private final DocDocumentMapper documentMapper;
    private final DocVersionMapper versionMapper;
    private final DocumentService documentService;
    private final DocumentAccessService documentAccessService;
    private final AiReviewProperties aiReviewProperties;

    /** 审批任务分页查询 */
    public PageResult<WorkflowTaskVo> page(WorkflowTaskQuery query, LoginUser user) {
        DocumentAccessFilter access = documentAccessService.buildFilter(user);
        Page<WorkflowTaskVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        IPage<WorkflowTaskVo> result = workflowTaskMapper.selectTaskPage(page, query, access);
        return PageResult.of(result);
    }

    /** 审批任务详情（含文档版本信息、附件与"我能不能处理"） */
    public WorkflowTaskDetailVo detail(Long taskId, LoginUser user) {
        DocumentAccessFilter access = documentAccessService.buildFilter(user);
        WorkflowTaskDetailVo detail = workflowTaskMapper.selectTaskDetail(taskId, access);
        if (detail == null) {
            throw new BizException(ResultCode.NOT_FOUND, "审批任务不存在或无权查看，请刷新后重试");
        }
        detail.setCanApprove(resolveCanApprove(detail, user));
        boolean demoReviewEligible = Boolean.TRUE.equals(detail.getCanApprove())
                && detail.getDocumentId() != null
                && detail.getDocumentId() >= 900001L && detail.getDocumentId() <= 900999L;
        detail.setCanAiReview(demoReviewEligible);
        detail.setAiReviewEnabled(demoReviewEligible && aiReviewProperties.isEnabled()
                && aiReviewProperties.getEndpoint() != null && !aiReviewProperties.getEndpoint().isBlank()
                && aiReviewProperties.getApiKey() != null && !aiReviewProperties.getApiKey().isBlank()
                && aiReviewProperties.getModel() != null && !aiReviewProperties.getModel().isBlank());
        return detail;
    }

    /**
     * 文档详情「审批流程」页签：版本筛选 + 审批状态/流程名称/当前节点 + 节点表。
     *
     * @param versionId 指定查看哪个版本，为空时取当前版本（没有当前版本就取最新一个版本）
     */
    public ApprovalFlowVo flow(Long documentId, Long versionId, LoginUser user) {
        DocDocument document = documentService.requireVisibleDocument(documentId, user);
        List<DocumentVersionVo> versions = versionMapper.selectVersions(documentId);

        ApprovalFlowVo vo = new ApprovalFlowVo();
        vo.setDocumentId(documentId);
        vo.setDocumentStatus(document.getStatus());
        vo.setVersions(versions.stream().map(version -> {
            ApprovalVersionOptionVo option = new ApprovalVersionOptionVo();
            option.setVersionId(version.getId());
            option.setVersionNo(version.getVersionNo());
            option.setIsCurrent(version.getIsCurrent());
            return option;
        }).toList());
        // 流程名称没有数据来源（表结构里没有流程模板），保持一致留空由前端显示 -
        vo.setFlowName(null);

        Long selectedVersionId = resolveVersionId(versions, versionId);
        vo.setVersionId(selectedVersionId);
        if (selectedVersionId == null) {
            vo.setNodes(List.of());
            return vo;
        }
        vo.setNodes(approvalLogMapper.selectFlowNodes(WorkflowBusinessType.DOC_VERSION_PUBLISH, selectedVersionId));
        vo.setCurrentNode(currentNodeOf(selectedVersionId));
        return vo;
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    /** 当前用户能否处理这条任务：待处理 + 对该文档有"审核"动作（超管跳过规则） */
    private boolean resolveCanApprove(WorkflowTaskDetailVo detail, LoginUser user) {
        if (!Objects.equals(detail.getTaskStatus(), ApprovalTaskStatus.PENDING) || detail.getDocumentId() == null) {
            return false;
        }
        DocDocument document = documentMapper.selectById(detail.getDocumentId());
        if (document == null) {
            return false;
        }
        DocumentAccessVo actions = documentAccessService.resolveActions(document, user);
        return Boolean.TRUE.equals(actions.getCanApprove());
    }

    /** 选中的版本：参数合法就用参数，否则用当前版本，再否则用最新一个版本 */
    private Long resolveVersionId(List<DocumentVersionVo> versions, Long versionId) {
        if (versionId != null && versions.stream().anyMatch(item -> Objects.equals(item.getId(), versionId))) {
            return versionId;
        }
        return versions.stream()
                .filter(item -> Objects.equals(item.getIsCurrent(), 1))
                .map(DocumentVersionVo::getId)
                .findFirst()
                .orElseGet(() -> versions.isEmpty() ? null : versions.get(0).getId());
    }

    /** 当前节点：该版本有进行中的审核时取待处理任务的节点名称，否则为空 */
    private String currentNodeOf(Long versionId) {
        WorkflowBusinessRecord record = businessRecordMapper.selectOne(Wrappers.<WorkflowBusinessRecord>lambdaQuery()
                .eq(WorkflowBusinessRecord::getBusinessType, WorkflowBusinessType.DOC_VERSION_PUBLISH)
                .eq(WorkflowBusinessRecord::getBusinessId, versionId)
                .in(WorkflowBusinessRecord::getStatus,
                        BusinessRecordStatus.PENDING_START, BusinessRecordStatus.IN_PROGRESS)
                .orderByDesc(WorkflowBusinessRecord::getId)
                .last("LIMIT 1"));
        if (record == null) {
            return null;
        }
        WorkflowApprovalTask task = approvalTaskMapper.selectOne(Wrappers.<WorkflowApprovalTask>lambdaQuery()
                .eq(WorkflowApprovalTask::getBusinessRecordId, record.getId())
                .eq(WorkflowApprovalTask::getTaskStatus, ApprovalTaskStatus.PENDING)
                .orderByDesc(WorkflowApprovalTask::getId)
                .last("LIMIT 1"));
        return task == null ? null : task.getNodeName();
    }
}
