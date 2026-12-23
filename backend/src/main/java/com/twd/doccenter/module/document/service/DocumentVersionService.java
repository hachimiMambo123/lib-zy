package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.ChangeType;
import com.twd.doccenter.common.constant.DocStatus;
import com.twd.doccenter.common.constant.DocVersionStatus;
import com.twd.doccenter.common.constant.DocVersionType;
import com.twd.doccenter.common.constant.FileUploadStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.DocChangeLogService;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.entity.DocVersion;
import com.twd.doccenter.module.document.entity.DocVersionRule;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.document.mapper.DocDocumentMapper;
import com.twd.doccenter.module.document.mapper.DocVersionMapper;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.notification.service.NotificationService;
import com.twd.doccenter.module.document.vo.DocumentVersionVo;
import com.twd.doccenter.module.file.entity.DocFileObject;
import com.twd.doccenter.module.file.mapper.DocFileObjectMapper;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 文档版本管理（需求 M05-009、M05-010）。
 *
 * <p>三条铁律在这里落地：
 * <ul>
 *   <li><b>版本号由规则生成</b>：文档级规则 → 分类规则 → 默认，交给模块六的
 *       {@code VersionRuleService.resolveRule} 与 {@code VersionNumberGenerator}；</li>
 *   <li><b>版本序号在文档内递增，靠唯一索引兜底</b>：先查最大值再插入，撞上唯一索引就重试
 *       （最多 {@value #MAX_SEQ_RETRY} 次），不使用"先查后写"的方式；</li>
 *   <li><b>同一文档只能有一条当前版本</b>：发布新版本时在同一事务里更新
 *       {@code doc_version.is_current} 与 {@code doc_document.current_version_id}、{@code latest_version_no}。</li>
 * </ul>
 *
 * <p>上传新版本分两步：文件已经由模块九的通用上传接口存进对象存储并返回 {@code fileId}，
 * 这里负责登记版本、生成版本号、回填 {@code file_id} 与 {@code file_upload_status}；
 * 上传失败时把版本置为"上传失败"并记下原因，页面上的「重试上传」可以重新绑定文件。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentVersionService {

    private static final String BIZ_UPLOAD = "VERSION_UPLOAD";
    private static final String BIZ_PUBLISH = "VERSION_PUBLISH";
    private static final String BIZ_ROLLBACK = "VERSION_ROLLBACK";

    /** 版本序号冲突时的最大重试次数 */
    private static final int MAX_SEQ_RETRY = 3;

    private final DocDocumentMapper documentMapper;
    private final DocVersionMapper versionMapper;
    private final DocCategoryMapper categoryMapper;
    private final DocFileObjectMapper fileObjectMapper;
    private final DocumentService documentService;
    private final VersionRuleService versionRuleService;
    private final DocChangeLogService docChangeLogService;
    private final OperLogService operLogService;
    private final NotificationService notificationService;
    private final com.twd.doccenter.module.search.service.SearchQueueService searchQueue;

    /** 获取版本已关联的预览件 ID。 */
    public Long previewFileId(Long versionId) {
        DocVersion version = versionMapper.selectById(versionId);
        return version == null ? null : version.getPreviewFileId();
    }

    /** 清除历史演示数据中误将原件 ID 写入预览件字段的值。 */
    @Transactional
    public boolean clearPreviewFile(Long versionId, Long expectedPreviewFileId) {
        return versionMapper.update(null, Wrappers.<DocVersion>lambdaUpdate()
                .eq(DocVersion::getId, versionId)
                .eq(DocVersion::getPreviewFileId, expectedPreviewFileId)
                .set(DocVersion::getPreviewFileId, null)) == 1;
    }

    /** 仅在预览件尚未关联时绑定，避免并发预览互相覆盖。 */
    @Transactional
    public boolean attachPreviewFile(Long versionId, Long expectedSourceFileId, Long previewFileId, Long operatorId) {
        return versionMapper.update(null, Wrappers.<DocVersion>lambdaUpdate()
                .eq(DocVersion::getId, versionId)
                .eq(DocVersion::getFileId, expectedSourceFileId)
                .isNull(DocVersion::getPreviewFileId)
                .set(DocVersion::getPreviewFileId, previewFileId)
                .set(DocVersion::getUpdatedBy, operatorId)) == 1;
    }

    /** 版本列表（含文件信息，当前版本排最前） */
    public List<DocumentVersionVo> listVersions(Long documentId, LoginUser user) {
        documentService.requireVisibleDocument(documentId, user);
        return versionMapper.selectVersions(documentId);
    }

    /**
     * 上传新版本：登记版本 + 按规则生成版本号 + 绑定文件。
     *
     * @param fileId        模块九通用上传返回的文件对象ID
     * @param versionNo     上传者手工填写的版本号，可为空（规则允许手工输入时才用得上）
     * @param bumpMajor     主次版本递增规则下是否升主版本
     * @param changeSummary 变更说明
     */
    @Transactional
    public Long uploadVersion(Long documentId, Long fileId, String versionNo, boolean bumpMajor,
                              String changeSummary, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = documentService.requireVisibleDocument(documentId, user);
        documentService.requireAction(document, user, DocumentAccessVo::getCanUploadVersion,
                "没有上传该文档版本的权限");
        if (fileId == null) {
            throw new BizException("请先上传文件");
        }
        DocFileObject file = fileObjectMapper.selectById(fileId);
        if (file == null) {
            throw new BizException("所选文件不存在，请重新上传");
        }

        DocVersionRule rule = versionRuleService.resolveRule(document.getVersionRuleId(),
                document.getDocNo(), categoryRuleId(document), categoryName(document));
        List<String> existingVersionNos = versionMapper.selectVersionNos(documentId);
        String generatedNo = versionRuleService.generateVersionNo(rule, existingVersionNos, versionNo, bumpMajor);

        DocVersion version = new DocVersion();
        version.setDocumentId(documentId);
        version.setVersionNo(generatedNo);
        version.setVersionType(existingVersionNos.isEmpty() ? DocVersionType.INITIAL : DocVersionType.REVISION);
        version.setChangeSummary(trimToNull(changeSummary));
        version.setFileId(fileId);
        version.setFileUploadStatus(FileUploadStatus.SUCCESS);
        version.setFileUploadedAt(LocalDateTime.now());
        version.setStatus(DocVersionStatus.DRAFT);
        version.setIsCurrent(0);
        version.setCreatedBy(user.getUserId());
        version.setUpdatedBy(user.getUserId());

        insertWithSeqRetry(version, documentId);
        docChangeLogService.record(documentId, version.getId(), ChangeType.UPLOAD_VERSION,
                null, "{\"versionNo\":\"" + generatedNo + "\"}", "上传版本：" + generatedNo, user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPLOAD, version.getId(),
                user.getUserId(), user.getRealName(), httpRequest);
        log.info("上传文档版本 docId={} versionId={} versionNo={} 操作人={}",
                documentId, version.getId(), generatedNo, user.getUsername());
        return version.getId();
    }

    /**
     * 发布版本：草稿/已驳回 → 已发布，并在同一事务里把它设为当前版本。
     *
     * <p>合法入口只有"草稿"与"已驳回"两个状态：<b>待审核的版本不能直接发布</b>——
     * 它已经交给审批处理，能发布的结论只有审批给；否则会出现"一边在审、一边已经生效"的怪状态。
     */
    @Transactional
    public void publish(Long documentId, Long versionId, LoginUser user, HttpServletRequest httpRequest) {
        DocDocument document = documentService.requireVisibleDocument(documentId, user);
        documentService.requireAction(document, user, DocumentAccessVo::getCanPublish, "没有发布版本的权限");

        DocVersion version = requireVersion(documentId, versionId);
        if (Objects.equals(version.getStatus(), DocVersionStatus.PENDING_APPROVAL)) {
            fail(BIZ_PUBLISH, versionId, user,
                    "该版本正在审核中，请等待审批结果，审核中的版本不能直接发布", httpRequest);
        }
        requirePublishable(document, version, (message) -> fail(BIZ_PUBLISH, versionId, user, message, httpRequest));
        applyPublishState(document, version, user,
                (message) -> fail(BIZ_PUBLISH, documentId, user, message, httpRequest));
        notificationService.documentPublished(document, version, user);

        docChangeLogService.record(documentId, versionId, ChangeType.PUBLISH,
                "{\"versionNo\":\"" + version.getVersionNo() + "\"}",
                "{\"versionNo\":\"" + version.getVersionNo() + "\",\"status\":\"PUBLISHED\"}",
                "发布版本：" + version.getVersionNo(), user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_PUBLISH, versionId,
                user.getUserId(), user.getRealName(), httpRequest);
    }

    /**
     * 审批通过后自动发布（审批配置 {@code autoPublishAfterApproved = 1} 时由模块七调用）。
     *
     * <p>为什么入口开在这里：发布要做的事（摘掉旧的当前版本、把这一条设为当前版本、回写文档的
     * {@code current_version_id} 与 {@code latest_version_no}）就是"同一文档只能有一条当前版本"
     * 这条不变式，只应该有一处实现。鉴权由调用方负责——审批通过本身就是审核权限的体现，
     * 审批人不必再有"发布"权限。
     *
     * <p>并发兜底：如果版本在这期间已经被人发布（状态已是已发布），审批照常结束，
     * 不再重复写发布状态，避免任务卡在"待处理"上出不来。
     */
    @Transactional
    public void publishByApproval(DocDocument document, DocVersion version, LoginUser approver) {
        if (Objects.equals(version.getStatus(), DocVersionStatus.PUBLISHED)) {
            log.warn("审批通过时版本已是已发布状态，跳过发布写入 versionId={} versionNo={}",
                    version.getId(), version.getVersionNo());
            return;
        }
        requirePublishable(document, version, message -> {
            throw new BizException(message);
        });
        applyPublishState(document, version, approver, message -> {
            throw new BizException(message);
        });
        notificationService.documentPublished(document, version, approver);
    }

    /**
     * 发布前的前置校验：已作废/已归档的文档不能发布，文件必须上传成功，已发布的不再发第二遍。
     *
     * <p>不校验"待审核"——审批通过后的自动发布正是从待审核状态发出去的，
     * 手工发布那条路径在 {@link #publish} 里单独拦。
     */
    private void requirePublishable(DocDocument document, DocVersion version, Consumer<String> onError) {
        if (Objects.equals(document.getStatus(), DocStatus.VOIDED)
                || Objects.equals(document.getStatus(), DocStatus.ARCHIVED)) {
            onError.accept("已作废或已归档的文档不能发布新版本，请先重新启用");
            return;
        }
        if (!Objects.equals(version.getFileUploadStatus(), FileUploadStatus.SUCCESS)) {
            onError.accept("该版本的文件尚未上传成功，不能发布");
            return;
        }
        if (Objects.equals(version.getStatus(), DocVersionStatus.PUBLISHED)) {
            onError.accept("该版本已经是已发布状态");
        }
    }

    /**
     * 发布的状态写入（发布与"审批通过后自动发布"共用）。
     *
     * <p>同一事务：先摘掉旧的当前版本，再把这一条设为当前版本并回写文档；
     * 文档带乐观锁版本号更新，影响行数为 0 时抛出，整个事务回滚——不会留下
     * "版本发布了但文档还指旧版本"的中间态。
     */
    private void applyPublishState(DocDocument document, DocVersion version, LoginUser operator,
                                   Consumer<String> onError) {
        versionMapper.update(null, Wrappers.<DocVersion>lambdaUpdate()
                .eq(DocVersion::getDocumentId, document.getId())
                .eq(DocVersion::getIsCurrent, 1)
                .set(DocVersion::getIsCurrent, 0)
                .set(DocVersion::getUpdatedBy, operator.getUserId()));

        DocVersion update = new DocVersion();
        update.setId(version.getId());
        update.setStatus(DocVersionStatus.PUBLISHED);
        update.setIsCurrent(1);
        update.setPublishTime(LocalDateTime.now());
        update.setPublishedBy(operator.getUserId());
        update.setUpdatedBy(operator.getUserId());
        if (versionMapper.updateById(update) != 1) {
            onError.accept("发布失败，请刷新后重试");
            return;
        }

        DocDocument documentUpdate = new DocDocument();
        documentUpdate.setId(document.getId());
        documentUpdate.setCurrentVersionId(version.getId());
        documentUpdate.setLatestVersionNo(version.getVersionNo());
        documentUpdate.setStatus(DocStatus.PUBLISHED);
        documentUpdate.setUpdatedBy(operator.getUserId());
        documentUpdate.setVersion(document.getVersion());
        if (documentMapper.updateById(documentUpdate) != 1) {
            onError.accept("该文档已被他人修改，请刷新后重试");
            return;
        }
        searchQueue.enqueue(document.getId());
    }

    /**
     * 版本回滚：把历史版本的内容作为<b>新版本</b>产生（版本类型为"回滚生成版"），
     * 而不是把历史版本直接改回当前——已发布版本的原文件不得被覆盖。
     */
    @Transactional
    public Long rollback(Long documentId, Long versionId, String changeSummary, LoginUser user,
                         HttpServletRequest httpRequest) {
        DocDocument document = documentService.requireVisibleDocument(documentId, user);
        documentService.requireAction(document, user, DocumentAccessVo::getCanPublish, "没有回滚版本的权限");
        DocVersion source = requireVersion(documentId, versionId);
        if (source.getFileId() == null) {
            fail(BIZ_ROLLBACK, versionId, user, "该版本没有可用的文件，不能回滚", httpRequest);
        }

        DocVersionRule rule = versionRuleService.resolveRule(document.getVersionRuleId(),
                document.getDocNo(), categoryRuleId(document), categoryName(document));
        List<String> existingVersionNos = versionMapper.selectVersionNos(documentId);
        String generatedNo = versionRuleService.generateVersionNo(rule, existingVersionNos, null, false);

        DocVersion version = new DocVersion();
        version.setDocumentId(documentId);
        version.setVersionNo(generatedNo);
        version.setVersionType(DocVersionType.ROLLBACK);
        version.setChangeSummary(trimToNull(changeSummary) == null
                ? "由版本 " + source.getVersionNo() + " 回滚生成" : changeSummary.trim());
        version.setFileId(source.getFileId());
        version.setPreviewFileId(source.getPreviewFileId());
        version.setFileUploadStatus(FileUploadStatus.SUCCESS);
        version.setFileUploadedAt(LocalDateTime.now());
        version.setStatus(DocVersionStatus.DRAFT);
        version.setIsCurrent(0);
        version.setCreatedBy(user.getUserId());
        version.setUpdatedBy(user.getUserId());
        insertWithSeqRetry(version, documentId);

        docChangeLogService.record(documentId, version.getId(), ChangeType.ROLLBACK,
                "{\"versionNo\":\"" + source.getVersionNo() + "\"}",
                "{\"versionNo\":\"" + generatedNo + "\"}",
                "回滚生成新版本：" + generatedNo + "（来源 " + source.getVersionNo() + "）", user);
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_ROLLBACK, version.getId(),
                user.getUserId(), user.getRealName(), httpRequest);
        return version.getId();
    }

    /** 重试上传：把上传失败的版本重新绑定到一个新上传的文件上 */
    @Transactional
    public void retryUpload(Long documentId, Long versionId, Long fileId, LoginUser user,
                            HttpServletRequest httpRequest) {
        DocDocument document = documentService.requireVisibleDocument(documentId, user);
        documentService.requireAction(document, user, DocumentAccessVo::getCanUploadVersion,
                "没有上传该文档版本的权限");
        DocVersion version = requireVersion(documentId, versionId);
        if (Objects.equals(version.getFileUploadStatus(), FileUploadStatus.SUCCESS)) {
            fail(BIZ_UPLOAD, versionId, user, "该版本的文件已经上传成功，无需重试", httpRequest);
        }
        if (fileId == null || fileObjectMapper.selectById(fileId) == null) {
            throw new BizException("所选文件不存在，请重新上传");
        }
        DocVersion update = new DocVersion();
        update.setId(versionId);
        update.setFileId(fileId);
        update.setFileUploadStatus(FileUploadStatus.SUCCESS);
        update.setFileUploadError(null);
        update.setFileUploadedAt(LocalDateTime.now());
        update.setUpdatedBy(user.getUserId());
        if (versionMapper.updateById(update) != 1) {
            fail(BIZ_UPLOAD, versionId, user, "重试上传失败，请刷新后重试", httpRequest);
        }
        operLogService.recordSuccess(OperModule.DOCUMENT, BIZ_UPLOAD, versionId,
                user.getUserId(), user.getRealName(), httpRequest);
    }

    /* ------------------------------ 内部工具 ------------------------------ */

    /**
     * 插入版本并保证版本序号在文档内递增；并发撞上唯一索引时重试。
     *
     * <p>为什么不用"取最大值 + 1 直接写"：两个人同时上传会算出同一个序号，
     * 唯一索引会让其中一个失败——重试一次拿到新的最大值即可，失败的代价只是一次重试。
     */
    private void insertWithSeqRetry(DocVersion version, Long documentId) {
        for (int attempt = 1; attempt <= MAX_SEQ_RETRY; attempt++) {
            Integer maxSeq = versionMapper.selectMaxSeq(documentId);
            version.setVersionSeq(maxSeq == null ? 1 : maxSeq + 1);
            try {
                versionMapper.insert(version);
                return;
            } catch (DuplicateKeyException ex) {
                log.warn("版本序号或版本号冲突，第 {} 次重试 docId={} versionNo={}",
                        attempt, documentId, version.getVersionNo());
                if (attempt == MAX_SEQ_RETRY) {
                    throw new BizException("版本号或版本序号冲突，请刷新后重试");
                }
            }
        }
    }

    private DocVersion requireVersion(Long documentId, Long versionId) {
        DocVersion version = versionId == null ? null : versionMapper.selectById(versionId);
        if (version == null || !Objects.equals(version.getDocumentId(), documentId)) {
            throw new BizException("版本不存在或不属于当前文档，请刷新后重试");
        }
        return version;
    }

    private Long categoryRuleId(DocDocument document) {
        DocCategory category = document.getCategoryId() == null ? null
                : categoryMapper.selectById(document.getCategoryId());
        return category == null ? null : category.getVersionRuleId();
    }

    private String categoryName(DocDocument document) {
        DocCategory category = document.getCategoryId() == null ? null
                : categoryMapper.selectById(document.getCategoryId());
        return category == null ? null : category.getCategoryName();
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
