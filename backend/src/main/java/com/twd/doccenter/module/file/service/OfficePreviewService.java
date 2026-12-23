package com.twd.doccenter.module.file.service;

import com.twd.doccenter.common.constant.FileObjectStatus;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.OfficePreviewProperties;
import com.twd.doccenter.module.document.service.DocumentVersionService;
import com.twd.doccenter.module.file.entity.DocFileObject;
import com.twd.doccenter.module.file.mapper.DocFileObjectMapper;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Service
@RequiredArgsConstructor
public class OfficePreviewService {
    private static final String PDF_TYPE = "application/pdf";
    private final OfficePreviewProperties properties;
    private final OfficeDocumentConverter converter;
    private final MinioStorage storage;
    private final DocFileObjectMapper fileMapper;
    private final DocumentVersionService versionService;
    private final PlatformTransactionManager transactionManager;
    private final ReentrantLock[] locks = java.util.stream.IntStream.range(0, 64)
            .mapToObj(i -> new ReentrantLock()).toArray(ReentrantLock[]::new);

    public DocFileObject previewFile(DocFileObject source, Long versionId, LoginUser user) {
        ReentrantLock lock = locks[Math.floorMod(versionId.hashCode(), locks.length)];
        lock.lock();
        try {
            Long cachedId = versionService.previewFileId(versionId);
            if (cachedId != null && !cachedId.equals(source.getId())) {
                DocFileObject cached = fileMapper.selectById(cachedId);
                if (cached != null && "pdf".equalsIgnoreCase(cached.getFileExt())
                        && Integer.valueOf(FileObjectStatus.SUCCESS).equals(cached.getUploadStatus())) return cached;
                throw new BizException("该版本关联的预览文件无效，请联系管理员");
            }
            if (cachedId != null && !versionService.clearPreviewFile(versionId, cachedId)) {
                cachedId = versionService.previewFileId(versionId);
                if (cachedId != null && !cachedId.equals(source.getId())) {
                    DocFileObject cached = fileMapper.selectById(cachedId);
                    if (cached != null && "pdf".equalsIgnoreCase(cached.getFileExt())
                            && Integer.valueOf(FileObjectStatus.SUCCESS).equals(cached.getUploadStatus())) return cached;
                    throw new BizException("该版本关联的预览文件无效，请联系管理员");
                }
            }
            return createAndAttach(source, versionId, user);
        } finally {
            lock.unlock();
        }
    }

    private DocFileObject createAndAttach(DocFileObject source, Long versionId, LoginUser user) {
        Path original = null;
        Path pdf = null;
        String objectKey = null;
        try {
            original = Files.createTempFile("office-source-", "." + source.getFileExt());
            long inputLimit = properties.getMaxInputMb() * 1024L * 1024L;
            storage.downloadToFile(source.getBucketName(), source.getObjectKey(), original, inputLimit);
            pdf = converter.convertToPdf(original, source.getFileExt());
            String uuid = UUID.randomUUID().toString().replace("-", "");
            String storedName = uuid + ".pdf";
            String originalName = pdfName(source.getOriginalFileName());
            objectKey = "doc/" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM")) + "/" + storedName;
            long size = Files.size(pdf);
            String md5 = digest(pdf, "MD5");
            String sha256 = digest(pdf, "SHA-256");
            storage.put(objectKey, pdf, size, PDF_TYPE);

            final String finalObjectKey = objectKey;
            DocFileObject persisted = new TransactionTemplate(transactionManager).execute(status -> {
                DocFileObject preview = new DocFileObject();
                preview.setBucketName(storage.bucketName());
                preview.setObjectKey(finalObjectKey);
                preview.setOriginalFileName(originalName);
                preview.setStoredFileName(storedName);
                preview.setFileExt("pdf");
                preview.setContentType(PDF_TYPE);
                preview.setFileSize(size);
                preview.setFileMd5(md5);
                preview.setFileSha256(sha256);
                preview.setUploadStatus(FileObjectStatus.SUCCESS);
                preview.setStorageType(1);
                preview.setCreatedBy(user.getUserId());
                fileMapper.insert(preview);
                if (!versionService.attachPreviewFile(versionId, source.getId(), preview.getId(), user.getUserId())) {
                    status.setRollbackOnly();
                    return null;
                }
                return preview;
            });
            if (persisted != null) return persisted;

            fileMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<DocFileObject>()
                    .eq("object_key", objectKey));
            storage.removeQuietly(objectKey);
            objectKey = null;
            Long winnerId = versionService.previewFileId(versionId);
            DocFileObject winner = winnerId == null ? null : fileMapper.selectById(winnerId);
            if (winner != null && "pdf".equalsIgnoreCase(winner.getFileExt())
                    && Integer.valueOf(FileObjectStatus.SUCCESS).equals(winner.getUploadStatus())) return winner;
            throw new BizException("版本文件已变化，请刷新后重试预览");
        } catch (BizException ex) {
            if (objectKey != null) storage.removeQuietly(objectKey);
            throw ex;
        } catch (Exception ex) {
            if (objectKey != null) storage.removeQuietly(objectKey);
            log.error("生成 Office 预览件失败 versionId={} 原因={}", versionId, ex.toString());
            throw new BizException("生成 Office 预览失败，请稍后重试或下载原文件");
        } finally {
            deleteQuietly(original);
            deleteQuietly(pdf);
        }
    }

    private String pdfName(String sourceName) {
        String base = sourceName == null ? "preview" : sourceName;
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        if (base.length() > 250) base = base.substring(0, 250);
        return base + ".pdf";
    }

    private String digest(Path path, String algorithm) throws Exception {
        var digest = java.security.MessageDigest.getInstance(algorithm);
        try (var input = Files.newInputStream(path)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private void deleteQuietly(Path path) {
        if (path == null) return;
        try { Files.deleteIfExists(path); } catch (IOException ex) { log.warn("Office 临时文件清理失败"); }
    }
}
