package com.twd.doccenter.module.audit.service;

import com.twd.doccenter.common.constant.AccessResult;
import com.twd.doccenter.common.web.ClientInfoUtils;
import com.twd.doccenter.module.audit.entity.DocAccessLog;
import com.twd.doccenter.module.audit.mapper.DocAccessLogMapper;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 文档访问日志写入（AGENTS.md 第 7 节"审计"）。
 *
 * <p>写入方是真正执行访问动作的代码：文件服务的在线预览与下载（模块九）、
 * 文档详情的查看与历史版本浏览（模块五）。调用方传入文档与版本 ID、访问类型与操作人。
 *
 * <p>写日志失败只记 WARN，不影响已经完成的访问——访问本身已经发生，
 * 因为它失败而给用户报错没有任何意义。
 *
 * <p>无权限的访问在 {@code JwtAuthInterceptor} 就被拦下（403），到不了这里：
 * 那时服务端拿不到"这次访问针对哪份文档"的上下文，强行补写只会留下假的访问记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocAccessLogService {

    private static final int FAIL_REASON_MAX_LENGTH = 255;

    private final DocAccessLogMapper docAccessLogMapper;

    /** 记录一次成功的文档访问（查看 / 预览 / 下载 / 看历史版本） */
    public void recordSuccess(Long documentId, Long versionId, int accessType,
                              LoginUser operator, HttpServletRequest request) {
        if (documentId == null) {
            log.warn("文档访问日志缺少文档ID，已跳过 accessType={} 操作人={}", accessType, operator.getUsername());
            return;
        }
        try {
            DocAccessLog accessLog = new DocAccessLog();
            accessLog.setDocumentId(documentId);
            accessLog.setVersionId(versionId);
            accessLog.setAccessType(accessType);
            accessLog.setOperatorUserId(operator.getUserId());
            accessLog.setOperatorName(ClientInfoUtils.truncate(operator.getRealName(), 64));
            accessLog.setIp(ClientInfoUtils.clientIp(request));
            accessLog.setResultStatus(AccessResult.SUCCESS);
            accessLog.setFailReason(null);
            docAccessLogMapper.insert(accessLog);
        } catch (Exception ex) {
            log.warn("文档访问日志写入失败 documentId={} versionId={} accessType={} 原因={}",
                    documentId, versionId, accessType, ex.getMessage());
        }
    }
}
