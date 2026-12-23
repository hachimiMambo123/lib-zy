package com.twd.doccenter.module.search;

import com.twd.doccenter.module.document.entity.*;
import com.twd.doccenter.module.document.mapper.*;
import com.twd.doccenter.module.document.service.DocumentAccessService;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.search.ai.*;
import com.twd.doccenter.module.search.entity.DocSearchChunk;
import com.twd.doccenter.module.search.mapper.DocSearchChunkMapper;
import com.twd.doccenter.module.search.service.*;
import com.twd.doccenter.security.LoginUser;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class DocumentSearchServiceTest {
    final SearchActivationService activation=mock(SearchActivationService.class);
    final DocDocumentMapper documents=mock(DocDocumentMapper.class);
    final DocVersionMapper versions=mock(DocVersionMapper.class);
    final DocumentAccessService access=mock(DocumentAccessService.class);
    final DocSearchChunkMapper chunks=mock(DocSearchChunkMapper.class);
    final HybridSearchService retrieval=mock(HybridSearchService.class);
    final AnswerModelClient model=mock(AnswerModelClient.class);
    final LoginUser user=new LoginUser();
    final DocumentSearchService service=new DocumentSearchService(activation,documents,versions,access,chunks,retrieval,model);
    DocDocument visible,hidden; DocVersion version;
    @BeforeEach void setup() {
        visible=new DocDocument(); visible.setId(1L);visible.setStatus(3);visible.setCurrentVersionId(11L);
        hidden=new DocDocument();hidden.setId(2L);hidden.setStatus(3);hidden.setCurrentVersionId(12L);
        version=version(11L,1L);
        when(documents.selectList(any())).thenReturn(List.of(visible,hidden));
        when(documents.selectById(1L)).thenReturn(visible);
        when(documents.selectById(2L)).thenReturn(hidden);
        when(versions.selectById(11L)).thenReturn(version);
        when(versions.selectById(12L)).thenReturn(version(12L,2L));
        DocumentAccessVo yes=new DocumentAccessVo();yes.setCanView(true);
        DocumentAccessVo no=new DocumentAccessVo();no.setCanView(false);
        when(access.resolveActions(visible,user)).thenReturn(yes);
        when(access.resolveActions(hidden,user)).thenReturn(no);
        when(activation.fingerprint()).thenReturn("fp");
    }
    DocVersion version(Long id,Long documentId) { var v=new DocVersion();v.setId(id);v.setDocumentId(documentId);v.setStatus(3);v.setIsCurrent(1);v.setFileUploadStatus(2);return v; }
    DocSearchChunk chunk(Long id,Long doc,Long ver,String text) { var c=new DocSearchChunk();c.setId(id);c.setDocumentId(doc);c.setVersionId(ver);c.setChunkText(text);c.setLocator("page:1");c.setFingerprint("fp");return c; }
    @Test void hiddenOrStaleVectorsNeverReachModelAndFailureRetainsSources() {
        when(retrieval.retrieve("问题",List.of(1L))).thenReturn(new HybridSearchService.Result(List.of(new HybridSearchService.Hit(21L,.1),new HybridSearchService.Hit(22L,.1),new HybridSearchService.Hit(23L,.1)),"KEYWORD"));
        when(chunks.selectById(21L)).thenReturn(chunk(21L,1L,11L,"允许的正文"));
        when(chunks.selectById(22L)).thenReturn(chunk(22L,2L,12L,"机密正文"));
        when(chunks.selectById(23L)).thenReturn(chunk(23L,1L,10L,"历史正文"));
        when(versions.selectById(10L)).thenReturn(version(10L,1L));
        when(model.answer(eq("问题"),anyList())).thenAnswer(invocation -> {
            List<?> sources=invocation.getArgument(1);assertThat(sources).hasSize(1);
            assertThat(sources.toString()).contains("允许的正文").doesNotContain("机密正文","历史正文");
            throw new SearchProviderException("model_down");
        });
        var result=service.query("问题",user);
        assertThat(result.answerAvailable()).isFalse();assertThat(result.sources()).hasSize(1);assertThat(result.message()).contains("回答生成失败");
        verify(retrieval).retrieve("问题",List.of(1L));
    }
    @Test void emptyScopeSkipsAllTextAndCloudCalls() {
        when(documents.selectList(any())).thenReturn(List.of(hidden));
        assertThat(service.query("问题",user).sources()).isEmpty();
        verifyNoInteractions(retrieval,chunks,model);
    }
    @Test void permissionChangeDuringAnswerDiscardsAnswerAndSources() {
        when(retrieval.retrieve(anyString(),anyList())).thenReturn(new HybridSearchService.Result(List.of(new HybridSearchService.Hit(21L,.1)),"HYBRID"));
        when(chunks.selectById(21L)).thenReturn(chunk(21L,1L,11L,"正文"));
        when(model.answer(anyString(),anyList())).thenAnswer(i -> { visible.setStatus(5);return "过期回答"; });
        var result=service.query("问题",user);assertThat(result.sources()).isEmpty();assertThat(result.answer()).isEmpty();
    }
    @Test void disabledStopsBeforeReadingDocuments() {
        doThrow(new com.twd.doccenter.common.exception.BizException("关闭")).when(activation).requireActive();
        assertThatThrownBy(() -> service.query("问题",user)).hasMessage("关闭");
        verify(documents,never()).selectList(any());verifyNoInteractions(retrieval,model);
    }
}
