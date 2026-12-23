package com.twd.doccenter.module.search.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.module.document.entity.*;
import com.twd.doccenter.module.document.mapper.*;
import com.twd.doccenter.module.file.mapper.DocFileObjectMapper;
import com.twd.doccenter.module.file.service.DocumentTextExtractor;
import com.twd.doccenter.module.search.ai.*;
import com.twd.doccenter.module.search.entity.*;
import com.twd.doccenter.module.search.mapper.*;
import io.minio.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import javax.sql.DataSource;
import java.sql.Connection;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class SearchIndexWorker {
    private final SearchQueueService queue;
    private final DocSearchTaskMapper tasks;
    private final DocSearchChunkMapper chunks;
    private final DocDocumentMapper documents;
    private final DocVersionMapper versions;
    private final DocFileObjectMapper files;
    private final SearchActivationService activation;
    private final DocumentTextExtractor extractor;
    private final SearchTextChunker chunker;
    private final EmbeddingClient embeddings;
    private final QdrantClient qdrant;
    private final MinioClient minio;
    private final TransactionTemplate tx;
    private final DataSource dataSource;

    @Scheduled(fixedDelayString="${app.ai-search.worker-delay-ms:5000}", initialDelay=15000)
    public void tick() {
        try {
            if (!queue.ready()) return;
            DocSearchTask task = tx.execute(status -> {
                var rows=tasks.claimable(); if (rows.isEmpty()) return null;
                var row=rows.getFirst(); row.setClaimToken(UUID.randomUUID().toString());
                tasks.claim(row.getDocumentId(),row.getClaimToken()); return row;
            });
            if (task!=null) run(task);
        } catch (Exception ex) { log.warn("智能索引调度 result=database_unavailable"); }
    }
    public void run(DocSearchTask task) {
        // 独立连接上的会话锁串行化同一文档的外部写入；网络调用期间不持有数据库事务。
        try (Connection connection=dataSource.getConnection()) {
            String lock="doc-search-"+task.getDocumentId();
            if (!lock(connection,"SELECT GET_LOCK(?,0)",lock)) { retry(task,"document_busy",false); return; }
            try {
                synchronize(task.getDocumentId());
                tasks.complete(task.getDocumentId(),task.getRevision(),task.getClaimToken());
            } finally { lock(connection,"SELECT RELEASE_LOCK(?)",lock); }
        } catch (DocumentTextExtractor.TextExtractionException ex) { retry(task,"unsupported_or_invalid_text",true); }
        catch (Exception ex) { retry(task,"index_dependency_failed",false); }
    }
    private boolean lock(Connection connection,String sql,String name) throws Exception {
        try(var stmt=connection.prepareStatement(sql)) {
            stmt.setString(1,name); try(var row=stmt.executeQuery()) { return row.next() && row.getInt(1)==1; }
        }
    }
    private void retry(DocSearchTask task,String category,boolean permanent) {
        tasks.retry(task.getDocumentId(),task.getRevision(),task.getClaimToken(),category,permanent);
        log.info("智能索引 documentId={} result={}",task.getDocumentId(),category);
    }
    public boolean current(DocDocument document, DocVersion version) {
        return document!=null && version!=null && Objects.equals(document.getStatus(),3)
                && Objects.equals(document.getCurrentVersionId(),version.getId()) && Objects.equals(version.getDocumentId(),document.getId())
                && Objects.equals(version.getStatus(),3) && Objects.equals(version.getIsCurrent(),1) && Objects.equals(version.getFileUploadStatus(),2);
    }
    private void synchronize(Long id) throws Exception {
        DocDocument document=documents.selectById(id);
        DocVersion version=document==null ? null : versions.selectById(document.getCurrentVersionId());
        if (!current(document,version)) { purge(id); return; }
        // 停用时仍处理清理；有效文档等待管理员重新启用后补建，不进行新的云端调用。
        if (!activation.active()) return;
        var file=files.selectById(version.getFileId());
        if (file==null || file.getFileSize()==null || file.getFileSize()>DocumentTextExtractor.MAX_BYTES)
            throw new DocumentTextExtractor.TextExtractionException("文件不可索引");
        byte[] bytes;
        try(var stream=minio.getObject(GetObjectArgs.builder().bucket(file.getBucketName()).object(file.getObjectKey()).build())) {
            bytes=stream.readNBytes(DocumentTextExtractor.MAX_BYTES+1);
        }
        var parts=chunker.split(id,version.getId(),extractor.extract(file.getFileExt(),bytes),activation.fingerprint());
        var stored=chunks.selectList(Wrappers.<DocSearchChunk>lambdaQuery().eq(DocSearchChunk::getDocumentId,id).orderByAsc(DocSearchChunk::getChunkNo));
        boolean same=stored.size()==parts.size();
        for(int i=0;same && i<parts.size();i++) same=Objects.equals(stored.get(i).getVersionId(),version.getId())
                && Objects.equals(stored.get(i).getFingerprint(),activation.fingerprint())
                && Objects.equals(stored.get(i).getContentHash(),parts.get(i).getContentHash())
                && Objects.equals(stored.get(i).getLocator(),parts.get(i).getLocator());
        // 关键词正文先落库；即使向量服务故障，新文档也能参与关键词检索。
        if (!same) tx.executeWithoutResult(status -> {
            chunks.delete(Wrappers.<DocSearchChunk>lambdaQuery().eq(DocSearchChunk::getDocumentId,id));
            for(var part:parts) chunks.insert(part);
        });
        else for(int i=0;i<parts.size();i++) parts.get(i).setId(stored.get(i).getId());
        qdrant.ensureCollection();
        List<List<Double>> vectors=new ArrayList<>();
        for(var part:parts) {
            if (!current(documents.selectById(id),versions.selectById(version.getId()))) { purge(id); return; }
            vectors.add(embeddings.embed(part.getChunkText()));
        }
        if (!current(documents.selectById(id),versions.selectById(version.getId()))) { purge(id); return; }
        // 全部嵌入成功后才替换向量，模型暂时失败不破坏同版本的已有向量。
        qdrant.deleteDocument(id);
        for(int i=0;i<parts.size();i++) qdrant.upsert(parts.get(i),vectors.get(i));
        if (!current(documents.selectById(id),versions.selectById(version.getId()))) purge(id);
    }
    private void purge(Long id) {
        // 先撤掉正文候选，向量清理失败由持久任务重试；查询还会校验业务状态。
        chunks.delete(Wrappers.<DocSearchChunk>lambdaQuery().eq(DocSearchChunk::getDocumentId,id));
        qdrant.deleteDocument(id);
    }
    @Scheduled(fixedDelayString="${app.ai-search.reconcile-delay-ms:300000}", initialDelay=30000)
    public void reconcile() {
        try {
            if (!queue.ready()) return;
            // 分页扫描，避免一次把所有业务文档加载进内存。
            if (activation.active()) qdrant.ensureCollection();
            long after=0;
            while (true) {
                var page=documents.selectList(Wrappers.<DocDocument>lambdaQuery().gt(DocDocument::getId,after).orderByAsc(DocDocument::getId).last("LIMIT 100"));
                if (page.isEmpty()) break;
                for(var doc:page) {
                    after=doc.getId();
                    var stored=chunks.selectList(Wrappers.<DocSearchChunk>lambdaQuery().eq(DocSearchChunk::getDocumentId,doc.getId()));
                    boolean eligible=current(doc,versions.selectById(doc.getCurrentVersionId()));
                    boolean dirty=!eligible && !stored.isEmpty();
                    if (eligible && activation.active()) {
                        dirty=stored.isEmpty() || stored.stream().anyMatch(c -> !Objects.equals(c.getVersionId(),doc.getCurrentVersionId())
                                || !activation.fingerprint().equals(c.getFingerprint())) || qdrant.count(doc.getId())!=stored.size();
                    }
                    if (dirty) tasks.reconcile(doc.getId());
                }
                if (page.size()<100) break;
            }
        } catch (Exception ex) { log.warn("智能索引补建 result=dependency_unavailable"); }
    }
}
