package com.twd.doccenter.module.search.service;

import com.twd.doccenter.module.search.mapper.DocSearchTaskMapper;
import com.twd.doccenter.config.properties.AiSearchProperties;
import com.twd.doccenter.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SearchQueueService {
    private final DocSearchTaskMapper tasks;
    private final AiSearchProperties properties;
    public boolean ready() { return tasks.tablesReady()==2; }
    /** 必须与原业务状态更新在同一事务中；模型故障不参与该事务。 */
    @Transactional(propagation=Propagation.MANDATORY)
    public void enqueue(Long documentId) {
        if (!ready()) {
            if (properties.isEnabled()) throw new BizException("请先执行智能检索数据库升级脚本");
            return;
        }
        tasks.enqueue(documentId);
    }
}
