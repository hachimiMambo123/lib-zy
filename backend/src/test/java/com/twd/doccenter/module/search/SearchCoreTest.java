package com.twd.doccenter.module.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.module.file.service.DocumentTextExtractor;
import com.twd.doccenter.module.search.ai.*;
import com.twd.doccenter.module.search.service.*;
import com.twd.doccenter.module.search.vo.SearchSourceVo;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class SearchCoreTest {
    @Test void chunksPreserveLocatorOverlapAndUnicode() {
        String value="技术规范😀".repeat(350);
        var chunks=new SearchTextChunker().split(1L,2L,List.of(new DocumentTextExtractor.SourceText("page:3",value)),"f");
        assertThat(chunks).hasSizeGreaterThan(2);
        assertThat(chunks).allSatisfy(c -> {
            assertThat(c.getChunkText().length()).isLessThanOrEqualTo(800);
            assertThat(c.getLocator()).isEqualTo("page:3");
            assertThat(Character.isLowSurrogate(c.getChunkText().charAt(0))).isFalse();
            assertThat(Character.isHighSurrogate(c.getChunkText().charAt(c.getChunkText().length()-1))).isFalse();
            assertThat(c.getContentHash()).hasSize(64);
        });
        assertThat(chunks.getLast().getChunkText()).endsWith("技术规范😀");
    }
    @Test void reciprocalRankFusionRewardsAgreementAndDeduplicates() {
        var results=HybridSearchService.fuse(List.of(1L,2L,2L),List.of(2L,3L));
        assertThat(results).extracting(HybridSearchService.Hit::chunkId).containsExactly(2L,1L,3L);
        assertThat(results.getFirst().score()).isCloseTo(1.0/62+1.0/61,within(0.000001));
    }
    @Test void answerRequiresValidCitationForEveryClaim() throws Exception {
        var source=new SearchSourceVo("S1",1L,"D1","文档",2L,"A",3L,"page:1","点检每天一次",0.1);
        var json=new ObjectMapper();
        assertThat(AnswerModelClient.validate(json.readTree("{\"claims\":[{\"text\":\"每天点检。\",\"citations\":[\"S1\"]}]}"),List.of(source))).contains("[S1]");
        assertThatThrownBy(() -> AnswerModelClient.validate(json.readTree("{\"claims\":[{\"text\":\"虚构\",\"citations\":[\"S2\"]}]}"),List.of(source))).isInstanceOf(SearchProviderException.class);
        assertThatThrownBy(() -> AnswerModelClient.validate(json.readTree("{\"claims\":[{\"text\":\"无来源\",\"citations\":[]}]}"),List.of(source))).isInstanceOf(SearchProviderException.class);
        assertThat(AnswerModelClient.validate(json.readTree("{\"claims\":[]}"),List.of(source))).isEmpty();
    }
    @Test void endpointsRejectCredentialLeakAndCloudPlaintext() {
        assertThatThrownBy(() -> SearchHttpClient.validateEndpoint("http://cloud.example/embeddings",true)).isInstanceOf(SearchProviderException.class);
        assertThatThrownBy(() -> SearchHttpClient.validateEndpoint("https://key:secret@example.org/chat",true)).isInstanceOf(SearchProviderException.class);
        assertThatThrownBy(() -> SearchHttpClient.validateEndpoint("https://example.org/chat?key=secret",true)).isInstanceOf(SearchProviderException.class);
        assertThatCode(() -> SearchHttpClient.validateEndpoint("http://127.0.0.1:6333/collections/test/points?wait=true",false)).doesNotThrowAnyException();
    }
    @Test void extractorRejectsMalformedUnsupportedAndEmptyText() {
        var extractor=new DocumentTextExtractor();
        assertThat(extractor.extract("txt","第一行\n第二行".getBytes(StandardCharsets.UTF_8))).extracting(DocumentTextExtractor.SourceText::location).containsExactly("line:1","line:2");
        assertThatThrownBy(() -> extractor.extract("txt",new byte[]{(byte)0xff})).isInstanceOf(DocumentTextExtractor.TextExtractionException.class);
        assertThatThrownBy(() -> extractor.extract("dwg",new byte[]{1})).isInstanceOf(DocumentTextExtractor.TextExtractionException.class);
        assertThatThrownBy(() -> extractor.extract("txt"," ".getBytes(StandardCharsets.UTF_8))).isInstanceOf(DocumentTextExtractor.TextExtractionException.class);
        assertThatThrownBy(() -> extractor.extract("txt","中".repeat(50001).getBytes(StandardCharsets.UTF_8))).isInstanceOf(DocumentTextExtractor.TextExtractionException.class);
    }
}
