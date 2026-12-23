package com.twd.doccenter.module.search.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.twd.doccenter.config.properties.AiSearchProperties;
import com.twd.doccenter.module.search.entity.DocSearchChunk;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
@RequiredArgsConstructor
public class QdrantClient {
    private final AiSearchProperties properties;
    private final SearchHttpClient http;
    private String url(String suffix) {
        if (!properties.getCollection().matches("[a-zA-Z0-9_-]{1,100}") || properties.getDimensions()<1 || properties.getDimensions()>65536)
            throw new SearchProviderException("collection_config");
        return properties.getQdrantEndpoint().replaceAll("/+$","")+"/collections/"+properties.getCollection()+suffix;
    }
    private JsonNode call(String suffix, String method, Object body) {
        JsonNode node=http.send(url(suffix),method,body,properties.getQdrantApiKey(),false);
        if (node.path("missing").asBoolean()) throw new SearchProviderException("collection_missing");
        return node;
    }
    public void ensureCollection() {
        JsonNode result=http.send(url(""),"GET",null,properties.getQdrantApiKey(),false);
        if (result.path("missing").asBoolean()) {
            call("","PUT",Map.of("vectors",Map.of("size",properties.getDimensions(),"distance","Cosine")));
            result=call("","GET",null);
        }
        JsonNode vectors=result.path("result").path("config").path("params").path("vectors");
        if (vectors.path("size").asInt()!=properties.getDimensions() || !"Cosine".equals(vectors.path("distance").asText()))
            throw new SearchProviderException("collection_dimensions");
    }
    public void upsert(DocSearchChunk chunk, List<Double> vector) {
        call("/points?wait=true","PUT",Map.of("points",List.of(Map.of("id",chunk.getId(),"vector",vector,
                "payload",Map.of("document_id",chunk.getDocumentId(),"version_id",chunk.getVersionId(),"chunk_id",chunk.getId())))));
    }
    private Map<String,Object> documentFilter(Long documentId) {
        return Map.of("must",List.of(Map.of("key","document_id","match",Map.of("value",documentId))));
    }
    public void deleteDocument(Long documentId) {
        // 丢失整个集合等价于没有该文档的旧点。
        http.send(url("/points/delete?wait=true"),"POST",Map.of("filter",documentFilter(documentId)),properties.getQdrantApiKey(),false);
    }
    public long count(Long documentId) {
        return call("/points/count","POST",Map.of("filter",documentFilter(documentId),"exact",true)).path("result").path("count").asLong();
    }
    public List<Long> query(List<Double> vector,List<Long> documentIds) {
        if (documentIds.isEmpty()) return List.of();
        var result=call("/points/query","POST",Map.of("query",vector,"filter",Map.of("must",List.of(
                Map.of("key","document_id","match",Map.of("any",documentIds)))),"limit",30,"score_threshold",0.35,"with_payload",false));
        List<Long> ids=new ArrayList<>();
        for (var point:result.path("result").path("points")) if (point.path("id").canConvertToLong()) ids.add(point.path("id").asLong());
        return ids;
    }
}
