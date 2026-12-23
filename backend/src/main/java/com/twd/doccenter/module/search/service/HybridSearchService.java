package com.twd.doccenter.module.search.service;

import com.twd.doccenter.module.search.ai.*;
import com.twd.doccenter.module.search.mapper.DocSearchChunkMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class HybridSearchService {
    private final DocSearchChunkMapper chunks;
    private final EmbeddingClient embeddings;
    private final QdrantClient qdrant;
    public record Hit(Long chunkId,double score) { }
    public record Result(List<Hit> hits,String mode) { }
    public Result retrieve(String question,List<Long> allowed) {
        if (allowed.isEmpty()) return new Result(List.of(),"KEYWORD");
        long keywordStarted = System.nanoTime();
        var keyword=chunks.keyword(question,allowed).stream().map(c -> c.getId()).toList();
        log.info("智能检索阶段 stage=keyword elapsedMs={} result=success hits={}",
                (System.nanoTime()-keywordStarted)/1_000_000, keyword.size());
        try {
            long embeddingStarted = System.nanoTime();
            var vector = embeddings.embed(question);
            log.info("智能检索阶段 stage=embedding elapsedMs={} result=success", (System.nanoTime()-embeddingStarted)/1_000_000);
            long vectorStarted = System.nanoTime();
            var semantic = qdrant.query(vector,allowed);
            log.info("智能检索阶段 stage=qdrant elapsedMs={} result=success hits={}",
                    (System.nanoTime()-vectorStarted)/1_000_000, semantic.size());
            return new Result(fuse(keyword,semantic),"HYBRID");
        } catch (SearchProviderException ex) {
            log.info("智能检索阶段 stage=semantic_retrieval result={} fallback=KEYWORD", ex.getMessage());
            return new Result(fuse(keyword,List.of()),"KEYWORD");
        }
    }
    public static List<Hit> fuse(List<Long> keyword,List<Long> semantic) {
        Map<Long,Double> scores=new HashMap<>();
        for(var list:List.of(keyword,semantic)) {
            List<Long> unique=list.stream().distinct().toList();
            for(int i=0;i<unique.size();i++) scores.merge(unique.get(i),1.0/(60+i+1),Double::sum);
        }
        return scores.entrySet().stream().sorted(Map.Entry.<Long,Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(e -> new Hit(e.getKey(),e.getValue())).toList();
    }
}
