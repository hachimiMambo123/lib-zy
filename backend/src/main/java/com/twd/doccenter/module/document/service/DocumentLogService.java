package com.twd.doccenter.module.document.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.module.audit.entity.DocAccessLog;
import com.twd.doccenter.module.audit.entity.DocChangeLog;
import com.twd.doccenter.module.audit.mapper.DocAccessLogMapper;
import com.twd.doccenter.module.audit.mapper.DocChangeLogMapper;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 文档详情的「审计日志」页签（需求 M05-014）：变更日志与访问日志的读取。
 *
 * <p>只读；两个日志表都只插入不更新不删除，因此这里没有写入口。读之前先确认当前用户
 * 对该文档"可查看"——日志里含操作人与 IP，不能让看不见文档的人通过日志接口旁路拿到信息。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentLogService {

    /** 单次最多返回的日志条数，避免一次拉出整表 */
    private static final int MAX_LIMIT = 200;

    private final DocChangeLogMapper docChangeLogMapper;
    private final DocAccessLogMapper docAccessLogMapper;
    private final DocumentService documentService;

    /** 变更日志（按时间倒序） */
    public List<DocChangeLog> changeLogs(Long documentId, int limit, LoginUser user) {
        documentService.requireVisibleDocument(documentId, user);
        return docChangeLogMapper.selectList(Wrappers.<DocChangeLog>lambdaQuery()
                .eq(DocChangeLog::getDocumentId, documentId)
                .orderByDesc(DocChangeLog::getId)
                .last("LIMIT " + safeLimit(limit)));
    }

    /** 访问日志（按时间倒序） */
    public List<DocAccessLog> accessLogs(Long documentId, int limit, LoginUser user) {
        documentService.requireVisibleDocument(documentId, user);
        return docAccessLogMapper.selectList(Wrappers.<DocAccessLog>lambdaQuery()
                .eq(DocAccessLog::getDocumentId, documentId)
                .orderByDesc(DocAccessLog::getId)
                .last("LIMIT " + safeLimit(limit)));
    }

    private int safeLimit(int limit) {
        if (limit <= 0) {
            return 50;
        }
        return Math.min(limit, MAX_LIMIT);
    }
}
