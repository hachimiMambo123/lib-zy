package com.twd.doccenter.module.search.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.module.document.entity.*;
import com.twd.doccenter.module.document.mapper.*;
import com.twd.doccenter.module.document.service.DocumentAccessService;
import com.twd.doccenter.module.search.ai.*;
import com.twd.doccenter.module.search.entity.DocSearchChunk;
import com.twd.doccenter.module.search.mapper.DocSearchChunkMapper;
import com.twd.doccenter.module.search.vo.*;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentSearchService {
    private final SearchActivationService activation;
    private final DocDocumentMapper documents;
    private final DocVersionMapper versions;
    private final DocumentAccessService access;
    private final DocSearchChunkMapper chunks;
    private final HybridSearchService retrieval;
    private final AnswerModelClient model;

    public SearchQueryResultVo query(String question,LoginUser user) {
        activation.requireActive();
        List<Long> allowed=new ArrayList<>();
        long permissionStarted=System.nanoTime();
        int checkedDocuments=0;
        long after=0;
        while (true) {
            var page=documents.selectList(Wrappers.<DocDocument>lambdaQuery().eq(DocDocument::getStatus,3)
                    .gt(DocDocument::getId,after).orderByAsc(DocDocument::getId).last("LIMIT 100"));
            if(page.isEmpty()) break;
            for(var doc:page) {
                after=doc.getId();
                checkedDocuments++;
                if (visible(doc,versions.selectById(doc.getCurrentVersionId()),user)) allowed.add(doc.getId());
            }
            if(page.size()<100) break;
        }
        log.info("智能检索阶段 stage=permission_scope elapsedMs={} result=success checked={} allowed={}",
                (System.nanoTime()-permissionStarted)/1_000_000, checkedDocuments, allowed.size());
        if(allowed.isEmpty()) return empty("KEYWORD");
        var result=retrieval.retrieve(question.trim(),allowed);
        List<SearchSourceVo> sources=new ArrayList<>();
        Set<Long> whitelist=new HashSet<>(allowed);
        // 候选可能来自过期向量或不可信提供方，必须逐项取回并复核，不能直接使用 payload 正文。
        long validationStarted=System.nanoTime();
        for(var hit:result.hits()) {
            DocSearchChunk chunk=chunks.selectById(hit.chunkId());
            if(chunk==null || !whitelist.contains(chunk.getDocumentId()) || !activation.fingerprint().equals(chunk.getFingerprint())) continue;
            DocDocument doc=documents.selectById(chunk.getDocumentId());
            DocVersion version=versions.selectById(chunk.getVersionId());
            if(!visible(doc,version,user)) continue;
            sources.add(new SearchSourceVo("S"+(sources.size()+1),doc.getId(),doc.getDocNo(),doc.getDocName(),version.getId(),version.getVersionNo(),
                    chunk.getId(),chunk.getLocator(),chunk.getChunkText(),hit.score()));
            if(sources.size()==8) break;
        }
        sources=recheck(sources,user);
        log.info("智能检索阶段 stage=source_validation elapsedMs={} result=success candidates={} sources={}",
                (System.nanoTime()-validationStarted)/1_000_000, result.hits().size(), sources.size());
        if(sources.isEmpty()) return empty(result.mode());
        String answer="";String message="";boolean available=false;
        try {
            answer=model.answer(question.trim(),sources);available=!answer.isBlank();
            if(!available) message="文档依据不足，无法可靠回答，请查看来源或调整问题。";
        } catch(SearchProviderException ex) { message="回答生成失败，仍可查看检索来源，请稍后重试。"; }
        activation.requireActive();
        long finalCheckStarted=System.nanoTime();
        var checked=recheck(sources,user);
        log.info("智能检索阶段 stage=final_permission_check elapsedMs={} result={} sources={}",
                (System.nanoTime()-finalCheckStarted)/1_000_000,
                checked.size()==sources.size()?"success":"permission_changed", checked.size());
        if(checked.size()!=sources.size()) return new SearchQueryResultVo("",false,result.mode(),"文档版本或权限已变化，请重新检索。",checked);
        return new SearchQueryResultVo(answer,available,result.mode(),message,List.copyOf(sources));
    }
    private List<SearchSourceVo> recheck(List<SearchSourceVo> sources,LoginUser user) {
        return sources.stream().filter(s -> visible(documents.selectById(s.documentId()),versions.selectById(s.versionId()),user)).toList();
    }
    private boolean visible(DocDocument doc,DocVersion version,LoginUser user) {
        return doc!=null && version!=null && Objects.equals(doc.getStatus(),3) && Objects.equals(version.getStatus(),3)
                && Objects.equals(doc.getCurrentVersionId(),version.getId()) && Objects.equals(version.getDocumentId(),doc.getId())
                && Objects.equals(version.getIsCurrent(),1) && Objects.equals(version.getFileUploadStatus(),2)
                && Boolean.TRUE.equals(access.resolveActions(doc,user).getCanView());
    }
    private SearchQueryResultVo empty(String mode) { return new SearchQueryResultVo("",false,mode,"未找到足够的文档依据，请调整问题或确认文档已发布并完成索引。",List.of()); }
}
