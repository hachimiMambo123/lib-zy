package com.twd.doccenter.module.search;

import com.twd.doccenter.module.document.entity.*;
import com.twd.doccenter.module.document.mapper.*;
import com.twd.doccenter.module.file.entity.DocFileObject;
import com.twd.doccenter.module.file.mapper.DocFileObjectMapper;
import com.twd.doccenter.module.file.service.DocumentTextExtractor;
import com.twd.doccenter.module.search.ai.*;
import com.twd.doccenter.module.search.entity.*;
import com.twd.doccenter.module.search.mapper.*;
import com.twd.doccenter.module.search.service.*;
import io.minio.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.support.TransactionTemplate;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.function.Consumer;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class SearchIndexWorkerTest {
    final DocSearchTaskMapper tasks=mock(DocSearchTaskMapper.class);
    final DocSearchChunkMapper chunks=mock(DocSearchChunkMapper.class);
    final DocDocumentMapper documents=mock(DocDocumentMapper.class);
    final DocVersionMapper versions=mock(DocVersionMapper.class);
    final DocFileObjectMapper files=mock(DocFileObjectMapper.class);
    final SearchActivationService activation=mock(SearchActivationService.class);
    final EmbeddingClient embeddings=mock(EmbeddingClient.class);
    final QdrantClient qdrant=mock(QdrantClient.class);
    final MinioClient minio=mock(MinioClient.class);
    final TransactionTemplate tx=mock(TransactionTemplate.class);
    final DataSource datasource=mock(DataSource.class);
    final SearchIndexWorker worker=new SearchIndexWorker(mock(SearchQueueService.class),tasks,chunks,documents,versions,files,
            activation,new DocumentTextExtractor(),new SearchTextChunker(),embeddings,qdrant,minio,tx,datasource);
    DocDocument document; DocVersion version; DocSearchTask task;
    @BeforeEach void setup() throws Exception {
        var connection=mock(Connection.class);var statement=mock(PreparedStatement.class);var row=mock(ResultSet.class);
        when(datasource.getConnection()).thenReturn(connection);when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(row);when(row.next()).thenReturn(true);when(row.getInt(1)).thenReturn(1);
        doAnswer(i -> {Consumer<org.springframework.transaction.TransactionStatus> callback=i.getArgument(0);callback.accept(null);return null;}).when(tx).executeWithoutResult(any());
        document=new DocDocument();document.setId(1L);document.setStatus(3);document.setCurrentVersionId(11L);
        version=new DocVersion();version.setId(11L);version.setDocumentId(1L);version.setStatus(3);version.setIsCurrent(1);version.setFileUploadStatus(2);version.setFileId(31L);
        when(documents.selectById(1L)).thenReturn(document);when(versions.selectById(11L)).thenReturn(version);
        when(activation.active()).thenReturn(true);when(activation.fingerprint()).thenReturn("fp");
        when(chunks.selectList(any())).thenReturn(List.of());
        doAnswer(i -> {DocSearchChunk chunk=i.getArgument(0);chunk.setId(41L);return 1;}).when(chunks).insert(any(DocSearchChunk.class));
        var file=new DocFileObject();file.setId(31L);file.setFileExt("txt");file.setFileSize(100L);file.setBucketName("fixture");file.setObjectKey("test.txt");when(files.selectById(31L)).thenReturn(file);
        var stream=mock(GetObjectResponse.class);when(stream.readNBytes(anyInt())).thenReturn("设备每天检查安全装置".getBytes(StandardCharsets.UTF_8));when(minio.getObject(any(GetObjectArgs.class))).thenReturn(stream);
        when(embeddings.embed(anyString())).thenReturn(List.of(.1,.2));
        task=new DocSearchTask();task.setDocumentId(1L);task.setRevision(1L);task.setClaimToken("claim");
    }
    @Test void indexesExactCurrentFileWithOnlyDerivedIdsAndCompletesTask() {
        worker.run(task);
        verify(chunks).insert(any(DocSearchChunk.class));verify(qdrant).upsert(argThat(c -> c.getId()==41L && c.getVersionId()==11L && c.getLocator().equals("line:1")),eq(List.of(.1,.2)));
        verify(tasks).complete(1L,1L,"claim");verify(tasks,never()).retry(anyLong(),anyLong(),anyString(),anyString(),anyBoolean());
    }
    @Test void archiveClearsBothStoresWithoutSendingTextEvenWhenDisabled() {
        document.setStatus(5);when(activation.active()).thenReturn(false);worker.run(task);
        verify(chunks).delete(any());verify(qdrant).deleteDocument(1L);verifyNoInteractions(embeddings,minio);verify(tasks).complete(1L,1L,"claim");
    }
    @Test void vectorOutageRetainsKeywordTextAndRetriesWithoutBreakingPublish() {
        doThrow(new SearchProviderException("offline")).when(qdrant).ensureCollection();worker.run(task);
        verify(chunks).insert(any(DocSearchChunk.class));verify(tasks).retry(1L,1L,"claim","index_dependency_failed",false);verify(tasks,never()).complete(anyLong(),anyLong(),anyString());
    }
    @Test void currentVersionChangeDuringEmbeddingPurgesStaleResult() {
        when(embeddings.embed(anyString())).thenAnswer(i -> {document.setCurrentVersionId(12L);return List.of(.1,.2);});worker.run(task);
        verify(qdrant).deleteDocument(1L);verify(chunks,times(2)).delete(any());verify(tasks).complete(1L,1L,"claim");
    }
    @Test void embeddingFailureDoesNotRemoveExistingVectors() {
        when(embeddings.embed(anyString())).thenThrow(new SearchProviderException("model_down"));
        worker.run(task);
        verify(qdrant,never()).deleteDocument(anyLong());
        verify(tasks).retry(1L,1L,"claim","index_dependency_failed",false);
    }
    @Test void unsupportedFileEndsWithFixedFailureCategory() {
        var file=new DocFileObject();file.setFileExt("dwg");file.setFileSize(100L);file.setBucketName("fixture");file.setObjectKey("test.dwg");when(files.selectById(31L)).thenReturn(file);
        worker.run(task);verify(tasks).retry(1L,1L,"claim","unsupported_or_invalid_text",true);verifyNoInteractions(embeddings,qdrant);
    }
}
