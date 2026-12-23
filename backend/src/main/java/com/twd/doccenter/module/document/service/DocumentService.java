package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.api.PageResult;
import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.common.constant.ChangeType;
import com.twd.doccenter.common.constant.DocAccessType;
import com.twd.doccenter.common.constant.DocStatus;
import com.twd.doccenter.common.constant.EnableStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.DocAccessLogService;
import com.twd.doccenter.module.audit.service.DocChangeLogService;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.dto.DocumentAccessFilter;
import com.twd.doccenter.module.document.dto.DocumentQuery;
import com.twd.doccenter.module.document.dto.DocumentSaveRequest;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.entity.DocDocumentExt;
import com.twd.doccenter.module.document.entity.DocDocumentTag;
import com.twd.doccenter.module.document.entity.DocPermissionRule;
import com.twd.doccenter.module.document.entity.DocTag;
import com.twd.doccenter.module.document.entity.DocVersion;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.document.mapper.DocDocumentExtMapper;
import com.twd.doccenter.module.document.mapper.DocDocumentMapper;
import com.twd.doccenter.module.document.mapper.DocDocumentTagMapper;
import com.twd.doccenter.module.document.mapper.DocPermissionRuleMapper;
import com.twd.doccenter.module.document.mapper.DocTagMapper;
import com.twd.doccenter.module.document.mapper.DocVersionMapper;
import com.twd.doccenter.module.document.mapper.DocVersionRuleMapper;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.document.vo.DocumentDetailVo;
import com.twd.doccenter.module.document.vo.DocumentExtValueVo;
import com.twd.doccenter.module.document.vo.DocumentVo;
import com.twd.doccenter.module.document.vo.PermissionSubjectVo;
import com.twd.doccenter.module.document.vo.TagVo;
import com.twd.doccenter.module.system.entity.SysDept;
import com.twd.doccenter.module.system.entity.SysUser;
import com.twd.doccenter.module.system.mapper.SysDeptMapper;
import com.twd.doccenter.module.system.mapper.SysUserMapper;
import com.twd.doccenter.module.workflow.service.ApprovalCloseService;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * 文档台账与文档主记录（需求 M05-001 ~ M05-007）。
 *
 * <p>几条口径：
 * <ul>
 *   <li><b>可见性在 SQL 里过滤</b>：台账与详情共用同一段可见性 SQL，
 *       看不见的文档在详情接口按"不存在"处理，不泄露它的存在；</li>
 *   <li><b>状态流转闭环</b>：草稿/待审核/已发布 →（作废）→ 已作废，已发布 →（归档）→ 已归档，
 *       已作废/已归档 →（重新启用）→ 已发布；其余流转一律拒绝；</li>
 *   <li><b>只有草稿能删</b>：已发布及以后的文档按"历史资料优先归档或作废"处理，
 *       删除接口明确拒绝；删除时同事务清掉它的版本、扩展字段值、标签关联与权限规则；</li>
 *   <li><b>变更留痕</b>：新建、改元数据、作废、归档、重新启用、删除草稿都写 {@code doc_change_log}
 *       （含前后 JSON 快照）；变更类型取字典里的取值，归档/作废统一记 {@code VOID} 并在说明里区分。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final String BIZ_CREATE = "DOCUMENT_INSERT";
    private static final String BIZ_UPDATE = "DOCUMENT_UPDATE";
    private static final String BIZ_VOID = "DOCUMENT_VOID";
    private static final String BIZ_ARCHIVE = "DOCUMENT_ARCHIVE";
    private static final String BIZ_ENABLE = "DOCUMENT_ENABLE";
    private static final String BIZ_DELETE = "DOCUMENT_DELETE";

    private final DocDocumentMapper documentMapper;
    private final DocVersionMapper versionMapper;
    private final DocDocumentExtMapper documentExtMapper;
    private final DocDocumentTagMapper documentTagMapper;
    private final DocPermissionRuleMapper permissionRuleMapper;
    private final DocTagMapper tagMapper;
    private final DocCategoryMapper categoryMapper;
    private final DocVersionRuleMapper versionRuleMapper;
    private final SysUserMapper sysUserMapper;
    private final SysDeptMapper sysDeptMapper;
    private final DocumentAccessService documentAccessService;
    private final ApprovalCloseService approvalCloseService;
    private final DocChangeLogService docChangeLogService;
    private final DocAccessLogService docAccessLogService;
    private final OperLogService operLogService;
    private final ObjectMapper objectMapper;
    private final com.twd.doccenter.module.search.service.SearchQueueService searchQueue;

    /** 台账分页查询（筛选 + 可见性） */
    public PageResult<DocumentVo> page(DocumentQuery query, LoginUser user) {
        DocumentAccessFilter access = documentAccessService.buildFilter(user);
        // 部门筛选按"所选部门 + 全部下级"匹配：选「总公司」即查看全部，选中间层级也不会漏掉其下级的文档。
        // 每次查询都由服务端重新展开，覆盖前端可能传入的 deptIds。
        query.setDeptIds(
                query.getDeptId() == null
                        ? List.of()
                        : new ArrayList<>(documentAccessService.deptSubtree(query.getDeptId())));
        Page<DocumentVo> page = new Page<>(query.getPageNum(), query.getPageSize());
        IPage<DocumentVo> result = documentMapper.selectDocumentPage(page, query, access);
        attachExtSummaries(result.getRecords());
        return PageResult.of(result);
    }

    /**
     * 台账「负责人」下拉的候选项（按账号 / 姓名模糊搜索，最多 50 条）。
     *
     * <p>由文档模块自己提供而不是复用系统管理的 {@code GET /api/system/users}：
     * 后者要求 {@code system:user:view}，只有台账权限的账号（普通用户、审批人员等）调它会被 403，
     * 负责人筛选与新增/编辑抽屉里的负责人下拉就成了空的。与「添加权限」弹窗的主体候选项
     * （{@code permission-subjects}）同款问题、同款修法，底层查询也复用同一个
     * {@code selectUserSubjects}。
     */
    public List<PermissionSubjectVo> ownerOptions(String keyword) {
        String trimmed = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return permissionRuleMapper.selectUserSubjects(trimmed);
    }

    /**
     * 文档详情（摘要 + 概览），看不见的按不存在处理。
     *
     * <p>看得见的情况下写一条 {@code access_type = 1 查看详情} 的访问日志。这是模块八做
     * 「文档访问日志」页时补上的：写入方的注释一直写着"文档详情的查看（模块五）"，
     * 但调用点一直没接上，页面上只有文件预览与下载的记录。
     */
    public DocumentDetailVo detail(Long id, LoginUser user, HttpServletRequest httpRequest) {
        DocumentAccessFilter access = documentAccessService.buildFilter(user);
        DocumentDetailVo detail = documentMapper.selectDocumentDetail(id, access);
        if (detail == null) {
            throw new BizException(ResultCode.NOT_FOUND, "文档不存在或无权访问，请刷新后重试");
        }
        detail.setVersionRuleName(resolveVersionRuleName(detail));
        detail.setTags(documentTagMapper.selectTagsByDocument(id));
        // 查看详情针对文档主信息，不挂版本（version_id 留空，与表注释一致）
        docAccessLogService.recordSuccess(id, null, DocAccessType.VIEW_DETAIL, user, httpRequest);
        return detail;
    }

    /** 当前用户对某文档可用的动作（详情页用它控制按钮显隐） */
    public DocumentAccessVo access(Long id, LoginUser user) {
        DocDocument doc = requireVisibleDocument(id, user);
        return documentAccessService.resolveActions(doc, user);
    }

    /** 新增文档（需求 M05-002） */
    @Transactional
    public Long create(DocumentSaveRequest request, LoginUser user, HttpServletRequest httpRequest) {
        String docNo = request.getDocNo().trim();
        requireDocNoAvailable(docNo, null);
        requireReferences(request);

        DocDocument document = new DocDocument();
        document.setDocNo(docNo);
        document.setDocName(request.getDocName().trim());
        document.setDrawingNo(trimToNull(request.getDrawingNo()));
        document.setCategoryId(request.getCategoryId());
        document.setDeptId(request.getDeptId());
        document.setOwnerUserId(request.getOwnerUserId());
        document.setVersionRuleId(request.getVersionRuleId());
        document.setParentDocumentId(request.getParentDocumentId());
        document.setAccessPolicy(request.accessPolicyOrDefault());
        document.setConfidentialityLevel(request.confidentialityLevelOrDefault());
        document.setControlLevel(request.controlLevelOrDefault());
        document.setSourceType(request.sourceTypeOrDefault());
        document.setKeywords(trimToNull(request.getKeywords()));
        document.setDescription(trimToNull(request.getDescription()));
        document.setEffectiveDate(request.getEffectiveDate());
        document.setExpiryDate(request.getExpiryDate());
        // 新文档从草稿开始；待审核由模块七的提交审核流程写入，发布走发布接口
        document.setStatus(DocStatus.DRAFT);
        document.setVersion(0L);
        document.setCreatedBy(user.getUserId());
        document.setUpdatedBy(user.getUserId());
        documentMapper.insert(document);

        saveTags(document.getId(), request.getTagIds());
        docChangeLogService.record(document.getId(), null, ChangeType.CREATE_DOC,
                null, snapshot(document), "新建文档：" + docNo, user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_CREATE, document.getId(),
                user.getUserId(), user.getRealName(), httpRequest);
        log.info("新增文档 docId={} docNo={} 操作人={}", document.getId(), docNo, user.getUsername());
        return document.getId();
    }

    /** 编辑文档基础信息与业务属性（需求 M05-004；编号不可改、状态走各自的入口） */
    @Transactional
    public void update(Long id, DocumentSaveRequest request, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument existing = requireVisibleDocument(id, user);
        requireEditMeta(existing, user, "没有编辑该文档的权限");
        requireReferences(request);

        DocDocument update = new DocDocument();
        update.setId(id);
        update.setDocName(request.getDocName().trim());
        update.setDrawingNo(trimToNull(request.getDrawingNo()));
        update.setCategoryId(request.getCategoryId());
        update.setDeptId(request.getDeptId());
        update.setOwnerUserId(request.getOwnerUserId());
        update.setVersionRuleId(request.getVersionRuleId());
        update.setParentDocumentId(request.getParentDocumentId());
        update.setAccessPolicy(request.accessPolicyOrDefault());
        update.setConfidentialityLevel(request.confidentialityLevelOrDefault());
        update.setControlLevel(request.controlLevelOrDefault());
        update.setSourceType(request.sourceTypeOrDefault());
        update.setKeywords(trimToNull(request.getKeywords()));
        update.setDescription(trimToNull(request.getDescription()));
        update.setEffectiveDate(request.getEffectiveDate());
        update.setExpiryDate(request.getExpiryDate());
        update.setUpdatedBy(user.getUserId());
        // 乐观锁：带上读到的版本号，影响行数为 0 说明有人先改了
        update.setVersion(existing.getVersion());
        int affectedRows = documentMapper.updateById(update);
        if (affectedRows != 1) {
            fail(BIZ_UPDATE, id, user, "该文档已被他人修改，请刷新后重试", httpRequest);
        }

        saveTags(id, request.getTagIds());
        DocDocument after = documentMapper.selectById(id);
        docChangeLogService.record(id, null, ChangeType.UPDATE_META,
                snapshot(existing), snapshot(after), "更新文档元数据：" + after.getDocNo(), user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, id,
                user.getUserId(), user.getRealName(), httpRequest);
    }

    /** 作废文档：草稿 / 待审核 / 已发布 → 已作废 */
    @Transactional
    public void voidDocument(Long id, String reason, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = requireVisibleDocument(id, user);
        requireAction(document, user, DocumentAccessVo::getCanVoid, "没有作废该文档的权限");
        int status = document.getStatus();
        if (status != DocStatus.DRAFT && status != DocStatus.PENDING_APPROVAL && status != DocStatus.PUBLISHED) {
            fail(BIZ_VOID, id, user, "当前状态（" + DocStatus.label(status) + "）不能作废", httpRequest);
        }
        changeStatus(document, DocStatus.VOIDED, user);
        docChangeLogService.record(id, null, ChangeType.VOID,
                snapshot(document), snapshot(loadDocument(id)),
                "文档作废" + (reason == null || reason.isBlank() ? "" : "：" + reason.trim()), user);
        // 文档作废后它名下版本上的审批已无意义，同事务把进行中的审核关掉（模块七提供，避免任务永远挂着）
        approvalCloseService.closeActiveApprovalsOfDocument(id, "文档已作废，审核自动关闭", user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_VOID, id,
                user.getUserId(), user.getRealName(), httpRequest);
    }

    /** 归档文档：已发布 → 已归档 */
    @Transactional
    public void archive(Long id, String reason, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = requireVisibleDocument(id, user);
        requireAction(document, user, DocumentAccessVo::getCanVoid, "没有归档该文档的权限");
        if (!Objects.equals(document.getStatus(), DocStatus.PUBLISHED)) {
            fail(BIZ_ARCHIVE, id, user,
                    "只有已发布的文档才能归档，当前状态：" + DocStatus.label(document.getStatus()), httpRequest);
        }
        changeStatus(document, DocStatus.ARCHIVED, user);
        // 归档同理：进行中的审核一起关掉
        approvalCloseService.closeActiveApprovalsOfDocument(id, "文档已归档，审核自动关闭", user);
        docChangeLogService.record(id, null, ChangeType.VOID,
                snapshot(document), snapshot(loadDocument(id)),
                "文档归档" + (reason == null || reason.isBlank() ? "" : "：" + reason.trim()), user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_ARCHIVE, id,
                user.getUserId(), user.getRealName(), httpRequest);
    }

    /** 重新启用：已作废 / 已归档 → 已发布 */
    @Transactional
    public void enable(Long id, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = requireVisibleDocument(id, user);
        requireAction(document, user, DocumentAccessVo::getCanVoid, "没有启用该文档的权限");
        int status = document.getStatus();
        if (status != DocStatus.VOIDED && status != DocStatus.ARCHIVED) {
            fail(BIZ_ENABLE, id, user,
                    "只有已作废或已归档的文档才能重新启用，当前状态：" + DocStatus.label(status), httpRequest);
        }
        changeStatus(document, DocStatus.PUBLISHED, user);
        docChangeLogService.record(id, null, ChangeType.UPDATE_META,
                snapshot(document), snapshot(loadDocument(id)), "文档重新启用", user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_ENABLE, id,
                user.getUserId(), user.getRealName(), httpRequest);
    }

    /**
     * 删除文档主记录（需求 M05-007）。
     *
     * <p>按"历史资料优先归档或作废、不要用删除代替"的口径，只允许删除**草稿**状态的文档；
     * 删除时同事务清理它的版本、扩展字段值、标签关联与权限规则（这些数据离不开文档），
     * 但有下级文档时拒绝——{@code doc_document.parent_document_id} 上有外键，先处理下级关系。
     */
    @Transactional
    public void delete(Long id, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = requireVisibleDocument(id, user);
        requireAction(document, user, DocumentAccessVo::getCanDelete, "只有草稿状态的文档才能删除，历史资料请归档或作废");
        int childCount = documentMapper.countChildren(id);
        if (childCount > 0) {
            fail(BIZ_DELETE, id, user, "该文档还有 " + childCount + " 个下级文档，请先处理下级文档关系", httpRequest);
        }

        documentExtMapper.delete(Wrappers.<DocDocumentExt>lambdaQuery()
                .eq(DocDocumentExt::getDocumentId, id));
        documentTagMapper.delete(Wrappers.<DocDocumentTag>lambdaQuery()
                .eq(DocDocumentTag::getDocumentId, id));
        permissionRuleMapper.delete(Wrappers.<DocPermissionRule>lambdaQuery()
                .eq(DocPermissionRule::getTargetType, 2)
                .eq(DocPermissionRule::getTargetId, id));
        versionMapper.delete(Wrappers.<DocVersion>lambdaQuery().eq(DocVersion::getDocumentId, id));
        searchQueue.enqueue(id);
        documentMapper.deleteById(id);

        docChangeLogService.record(id, null, ChangeType.UPDATE_META,
                snapshot(document), null, "删除草稿文档：" + document.getDocNo(), user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_DELETE, id,
                user.getUserId(), user.getRealName(), httpRequest);
        log.info("删除草稿文档 docId={} docNo={} 操作人={}", id, document.getDocNo(), user.getUsername());
    }

    /**
     * 绑定 / 解绑标签（详情页「绑定标签」，需求 M05-016）。
     *
     * <p>整表覆盖：传进来的就是这份文档最终的标签集合。标签属于元数据，
     * 因此要求"可编辑元数据"这个动作权限，并写一条变更日志。
     */
    @Transactional
    public void bindTags(Long id, List<Long> tagIds, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = requireVisibleDocument(id, user);
        requireEditMeta(document, user, "没有编辑该文档标签的权限");
        saveTags(id, tagIds);
        List<TagVo> tags = documentTagMapper.selectTagsByDocument(id);
        String names = tags.isEmpty() ? "（清空）" : tags.stream().map(TagVo::getTagName).collect(java.util.stream.Collectors.joining("、"));
        docChangeLogService.record(id, null, ChangeType.UPDATE_META, null, null,
                "更新文档标签：" + names, user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, id,
                user.getUserId(), user.getRealName(), httpRequest);
    }

    /**
     * 单独设置文档的版本规则（系统台账里的「设置文档版本规则」按钮）。
     *
     * <p>与编辑文档里的「版本规则」是同一个字段，这里给一个只管这一项的入口：
     * 只想换版本号规则时不必把整份文档的元数据都提交一遍。
     */
    @Transactional
    public void setVersionRule(Long id, Long versionRuleId, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = requireVisibleDocument(id, user);
        requireEditMeta(document, user, "没有设置该文档版本规则的权限");
        if (versionRuleId != null) {
            var rule = versionRuleMapper.selectById(versionRuleId);
            if (rule == null) {
                throw new BizException("所选版本规则不存在，请刷新后重试");
            }
            if (Objects.equals(rule.getStatus(), EnableStatus.DISABLED)) {
                throw new BizException("所选版本规则已停用，请另选一条");
            }
        }

        DocDocument update = new DocDocument();
        update.setId(id);
        update.setVersionRuleId(versionRuleId);
        update.setUpdatedBy(user.getUserId());
        update.setVersion(document.getVersion());
        if (documentMapper.updateById(update) != 1) {
            fail(BIZ_UPDATE, id, user, "该文档已被他人修改，请刷新后重试", httpRequest);
        }
        docChangeLogService.record(id, null, ChangeType.UPDATE_META, null, null,
                versionRuleId == null ? "清除文档版本规则（改为继承分类）" : "设置文档版本规则", user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPDATE, id,
                user.getUserId(), user.getRealName(), httpRequest);
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    /** 取文档并要求"看得见"；看不见时按不存在处理（模块七的提交审核与审批流程复用同一段口径） */
    public DocDocument requireVisibleDocument(Long id, LoginUser user) {
        DocDocument document = id == null ? null : documentMapper.selectById(id);
        if (document == null) {
            throw new BizException(ResultCode.NOT_FOUND, "文档不存在或已被删除，请刷新后重试");
        }
        DocumentAccessFilter access = documentAccessService.buildFilter(user);
        if (!access.isAdmin()) {
            DocumentAccessVo actions = documentAccessService.resolveActions(document, user);
            if (!Boolean.TRUE.equals(actions.getCanView())) {
                throw new BizException(ResultCode.FORBIDDEN, "无权访问该文档");
            }
        }
        return document;
    }

    /** 动作级校验：前端隐藏按钮只是体验，服务端逐个动作再判一次（模块七复用它判定"可审核"） */
    public void requireAction(DocDocument document, LoginUser user,
                              Function<DocumentAccessVo, Boolean> action, String message) {
        DocumentAccessVo actions = documentAccessService.resolveActions(document, user);
        if (!Boolean.TRUE.equals(action.apply(actions))) {
            throw new BizException(ResultCode.FORBIDDEN, message);
        }
    }

    /** 编辑类操作在归档文档上返回明确的状态提示，其余状态继续按权限提示处理。 */
    public void requireEditMeta(DocDocument document, LoginUser user, String permissionMessage) {
        if (Objects.equals(document.getStatus(), DocStatus.ARCHIVED)) {
            throw new BizException(ResultCode.FORBIDDEN, "文档已归档，无法编辑");
        }
        requireAction(document, user, DocumentAccessVo::getCanEditMeta, permissionMessage);
    }

    private void changeStatus(DocDocument document, int status, LoginUser user) {
        DocDocument update = new DocDocument();
        update.setId(document.getId());
        update.setStatus(status);
        update.setUpdatedBy(user.getUserId());
        update.setVersion(document.getVersion());
        int affectedRows = documentMapper.updateById(update);
        if (affectedRows != 1) {
            throw new BizException("该文档已被他人修改，请刷新后重试");
        }
        searchQueue.enqueue(document.getId());
    }

    private DocDocument loadDocument(Long id) {
        return documentMapper.selectById(id);
    }

    /** 标签整表覆盖：先删后插，避免"界面上取消了其实还在" */
    private void saveTags(Long documentId, List<Long> tagIds) {
        documentTagMapper.delete(Wrappers.<DocDocumentTag>lambdaQuery()
                .eq(DocDocumentTag::getDocumentId, documentId));
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        List<Long> distinct = tagIds.stream().filter(Objects::nonNull).distinct().toList();
        for (Long tagId : distinct) {
            DocTag tag = tagMapper.selectById(tagId);
            if (tag == null) {
                throw new BizException("所选标签不存在或已被删除，请刷新后重试");
            }
            DocDocumentTag relation = new DocDocumentTag();
            relation.setDocumentId(documentId);
            relation.setTagId(tagId);
            documentTagMapper.insert(relation);
        }
    }

    private void requireDocNoAvailable(String docNo, Long excludeId) {
        DocDocument existing = documentMapper.selectOne(Wrappers.<DocDocument>lambdaQuery()
                .eq(DocDocument::getDocNo, docNo));
        if (existing != null && !Objects.equals(existing.getId(), excludeId)) {
            throw new BizException("文档编号已存在：" + docNo);
        }
    }

    /** 关联对象的存在性校验：分类、部门、负责人、版本规则、父级文档 */
    private void requireReferences(DocumentSaveRequest request) {
        DocCategory category = request.getCategoryId() == null ? null
                : categoryMapper.selectById(request.getCategoryId());
        if (category == null) {
            throw new BizException("所选分类不存在或已被删除，请刷新后重试");
        }
        if (request.getDeptId() != null && sysDeptMapper.selectById(request.getDeptId()) == null) {
            throw new BizException("所选部门不存在或已被删除，请刷新后重试");
        }
        if (request.getOwnerUserId() != null) {
            SysUser owner = sysUserMapper.selectById(request.getOwnerUserId());
            if (owner == null) {
                throw new BizException("所选负责人不存在或已被删除，请刷新后重试");
            }
        }
        if (request.getVersionRuleId() != null) {
            var rule = versionRuleMapper.selectById(request.getVersionRuleId());
            if (rule == null) {
                throw new BizException("所选版本规则不存在，请刷新后重试");
            }
            if (Objects.equals(rule.getStatus(), EnableStatus.DISABLED)) {
                throw new BizException("所选版本规则已停用，请另选一条");
            }
        }
        if (request.getParentDocumentId() != null) {
            DocDocument parent = documentMapper.selectById(request.getParentDocumentId());
            if (parent == null) {
                throw new BizException("所选父级文档不存在或已被删除，请刷新后重试");
            }
        }
    }

    /** 详情里的版本规则名称：文档级优先，其次是分类绑定的 */
    private String resolveVersionRuleName(DocumentDetailVo detail) {
        if (detail.getVersionRuleId() != null) {
            var rule = versionRuleMapper.selectById(detail.getVersionRuleId());
            return rule == null ? null : rule.getRuleName();
        }
        if (detail.getCategoryId() == null) {
            return null;
        }
        DocCategory category = categoryMapper.selectById(detail.getCategoryId());
        if (category == null || category.getVersionRuleId() == null) {
            return null;
        }
        var rule = versionRuleMapper.selectById(category.getVersionRuleId());
        return rule == null ? null : rule.getRuleName();
    }

    /** 列表行的扩展字段汇总：一次查完这一页文档的字段值，再按文档分组拼成"字段名: 值" */
    private void attachExtSummaries(List<DocumentVo> records) {
        if (records.isEmpty()) {
            return;
        }
        List<Long> ids = records.stream().map(DocumentVo::getId).toList();
        List<DocumentExtValueVo> summaries = documentMapper.selectExtSummaries(ids);
        Map<Long, List<String>> grouped = new LinkedHashMap<>();
        for (DocumentExtValueVo summary : summaries) {
            grouped.computeIfAbsent(summary.getDocumentId(), key -> new ArrayList<>())
                    .add(summary.getFieldName() + ": " + summary.getValue());
        }
        records.forEach(record -> record.setExtValues(grouped.getOrDefault(record.getId(), List.of())));
    }

    private String snapshot(DocDocument document) {
        if (document == null) {
            return null;
        }
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("docNo", document.getDocNo());
            map.put("docName", document.getDocName());
            map.put("drawingNo", document.getDrawingNo());
            map.put("categoryId", document.getCategoryId());
            map.put("deptId", document.getDeptId());
            map.put("ownerUserId", document.getOwnerUserId());
            map.put("versionRuleId", document.getVersionRuleId());
            map.put("parentDocumentId", document.getParentDocumentId());
            map.put("accessPolicy", document.getAccessPolicy());
            map.put("confidentialityLevel", document.getConfidentialityLevel());
            map.put("controlLevel", document.getControlLevel());
            map.put("sourceType", document.getSourceType());
            map.put("status", document.getStatus());
            map.put("latestVersionNo", document.getLatestVersionNo());
            map.put("keywords", document.getKeywords());
            map.put("description", document.getDescription());
            return objectMapper.writeValueAsString(map);
        } catch (Exception ex) {
            log.warn("文档快照序列化失败 docId={} 原因={}", document.getId(), ex.getMessage());
            return null;
        }
    }

    private void fail(String bizType, Long bizId, LoginUser operator, String message,
                      HttpServletRequest httpRequest) {
        operLogService.recordFailure(OperModule.DOCUMENT, bizType, bizId,
                operator.getUserId(), operator.getRealName(), message, httpRequest);
        throw new BizException(message);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
