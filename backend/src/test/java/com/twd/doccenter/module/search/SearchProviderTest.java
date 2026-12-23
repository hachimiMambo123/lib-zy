package com.twd.doccenter.module.search;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import com.twd.doccenter.config.properties.AiSearchProperties;
import com.twd.doccenter.module.search.ai.*;
import org.junit.jupiter.api.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SearchProviderTest {
    HttpServer server;String endpoint;final ObjectMapper json=new ObjectMapper();
    @BeforeEach void start() throws Exception { server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);server.start();endpoint="http://127.0.0.1:"+server.getAddress().getPort(); }
    @AfterEach void stop() { server.stop(0); }
    @Test void semanticFilterIsRequiredAndContainsOnlyAllowedIds() {
        AtomicReference<JsonNode> body=new AtomicReference<>();
        server.createContext("/collections/documents/points/query",exchange -> {
            body.set(json.readTree(exchange.getRequestBody()));
            byte[] reply="{\"result\":{\"points\":[{\"id\":42}]}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,reply.length);exchange.getResponseBody().write(reply);exchange.close();
        });
        var props=new AiSearchProperties();props.setQdrantEndpoint(endpoint);props.setCollection("documents");
        var qdrant=new QdrantClient(props,new SearchHttpClient(props,json));
        assertThat(qdrant.query(List.of(0.2,0.3),List.of())).isEmpty();assertThat(body.get()).isNull();
        assertThat(qdrant.query(List.of(0.2,0.3),List.of(1L,3L))).containsExactly(42L);
        assertThat(body.get().path("filter").path("must").path(0).path("match").path("any").toString()).isEqualTo("[1,3]");
        assertThat(body.get().path("with_payload").asBoolean()).isFalse();
    }
    @Test void providerErrorCannotLeakResponseAndOversizeResponseIsRejected() {
        server.createContext("/failure",exchange -> {
            byte[] reply="secret-business-text-key".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(500,reply.length);exchange.getResponseBody().write(reply);exchange.close();
        });
        server.createContext("/large",exchange -> {
            byte[] reply=new byte[2*1024*1024+1];exchange.sendResponseHeaders(200,reply.length);
            try { exchange.getResponseBody().write(reply); } finally { exchange.close(); }
        });
        var http=new SearchHttpClient(new AiSearchProperties(),json);
        assertThatThrownBy(() -> http.send(endpoint+"/failure","POST",Map.of("text","private"),"secret-key",true))
                .isInstanceOf(SearchProviderException.class).hasMessage("provider_http_error");
        assertThatThrownBy(() -> http.send(endpoint+"/large","GET",null,"",true)).isInstanceOf(SearchProviderException.class);
    }
    @Test void vectorOutageRetainsKeywordCandidates() {
        var mapper=mock(com.twd.doccenter.module.search.mapper.DocSearchChunkMapper.class);
        var embed=mock(EmbeddingClient.class);var qdrant=mock(QdrantClient.class);
        var chunk=new com.twd.doccenter.module.search.entity.DocSearchChunk();chunk.setId(5L);
        when(mapper.keyword("设备",List.of(1L))).thenReturn(List.of(chunk));when(embed.embed("设备")).thenThrow(new SearchProviderException("down"));
        var result=new com.twd.doccenter.module.search.service.HybridSearchService(mapper,embed,qdrant).retrieve("设备",List.of(1L));
        assertThat(result.mode()).isEqualTo("KEYWORD");assertThat(result.hits()).extracting(h -> h.chunkId()).containsExactly(5L);
        verifyNoInteractions(qdrant);
    }
}
