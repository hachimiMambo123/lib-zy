package com.twd.doccenter.module.audit.service;

import com.twd.doccenter.config.properties.MinioProperties;
import com.twd.doccenter.module.audit.entity.DocChangeLog;
import com.twd.doccenter.module.audit.mapper.DocChangeLogMapper;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 文档变更日志写入（AGENTS.md 第 7 节"审计"）。
 *
 * <p>写入方显式给出文档、版本、变更类型与前后快照；本类只负责落库。
 * 与访问日志同理，写日志失败只记 WARN，不因为"没记上日志"把已经完成的业务动作回滚掉——
 * 业务动作本身已经生效，回滚只会让状态与用户看到的不一致。
 *
 * <p>快照由调用方用 JSON 字符串给（{@code before_json} / {@code after_json}），
 * 本类不解析内容，也不做脱敏之外的加工。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocChangeLogService {

    /** 变更说明列宽 */
    private static final int SUMMARY_MAX_LENGTH = 1000;

    private final DocChangeLogMapper docChangeLogMapper;
    private final MinioProperties minioProperties;

    /**
     * 记录一次文档变更。
     *
     * @param changeType    变更类型（{@code ChangeType} 里的取值）
     * @param beforeJson    变更前快照，可为空（新建时没有"前"）
     * @param afterJson     变更后快照，可为空
     * @param changeSummary 一句话说明，超长按列宽截断
     */
    public void record(Long documentId, Long versionId, String changeType,
                       String beforeJson, String afterJson, String changeSummary,
                       LoginUser operator) {
        if (documentId == null) {
            log.warn("文档变更日志缺少文档ID，已跳过 changeType={}", changeType);
            return;
        }
        try {
            DocChangeLog changeLog = new DocChangeLog();
            changeLog.setDocumentId(documentId);
            changeLog.setVersionId(versionId);
            changeLog.setChangeType(changeType);
            changeLog.setBeforeJson(beforeJson);
            changeLog.setAfterJson(afterJson);
            changeLog.setChangeSummary(truncate(changeSummary));
            changeLog.setOperatorUserId(operator.getUserId());
            changeLog.setOperatorName(operator.getRealName());
            docChangeLogMapper.insert(changeLog);
        } catch (Exception ex) {
            log.warn("文档变更日志写入失败 documentId={} changeType={} 原因={}",
                    documentId, changeType, ex.getMessage());
        }
    }

    private String truncate(String value) {
        if (value == null || value.length() <= SUMMARY_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, SUMMARY_MAX_LENGTH);
    }
}
