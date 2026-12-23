package com.twd.doccenter.module.file.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.twd.doccenter.common.constant.FileObjectStatus;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.document.entity.DocCategory;
import com.twd.doccenter.module.document.mapper.DocCategoryMapper;
import com.twd.doccenter.module.file.entity.DocFileObject;
import com.twd.doccenter.module.file.mapper.DocFileObjectMapper;
import com.twd.doccenter.module.file.vo.ContentRecognitionVo;
import com.twd.doccenter.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts conservative metadata suggestions from supported text-bearing files. */
@Service
@RequiredArgsConstructor
public class FileContentRecognitionService {
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final Pattern DOC_NO = Pattern.compile("(?im)(?:文档编号|文件编号|编号|DOC(?:UMENT)?\\s*(?:NO|#))\\s*[:：]?\\s*([A-Z0-9][A-Z0-9._/-]{2,63})");
    private static final Pattern DOC_NAME = Pattern.compile("(?im)^\\s*(?:文档名称|文件名称|标题)\\s*[:：]\\s*(.{2,255})\\s*$");
    private static final Pattern DATE = Pattern.compile("(?im)(?:生效日期|生效时间|发布日期|日期|DATE)\\s*[:：]?\\s*(20\\d{2}[-年/.]\\d{1,2}[-月/.]\\d{1,2})");
    private final DocFileObjectMapper fileMapper;
    private final DocCategoryMapper categoryMapper;
    private final MinioStorage storage;
    private final DocumentTextExtractor extractor;

    public ContentRecognitionVo recognize(Long fileId, LoginUser user) {
        DocFileObject file = fileMapper.selectById(fileId);
        if (file == null || !Integer.valueOf(FileObjectStatus.SUCCESS).equals(file.getUploadStatus())) {
            throw new BizException("文件不存在或尚未上传成功");
        }
        if (!user.isAdmin() && !user.getUserId().equals(file.getCreatedBy())) {
            throw new BizException("无权识别该文件内容");
        }
        ContentRecognitionVo result = new ContentRecognitionVo();
        result.setFileId(fileId);
        result.setDocName(nameFromFile(file.getOriginalFileName()));
        Path temp = null;
        try {
            temp = Files.createTempFile("content-recognition-", ".tmp");
            storage.downloadToFile(file.getBucketName(), file.getObjectKey(), temp, MAX_BYTES);
            byte[] bytes = Files.readAllBytes(temp);
            String text = extractor.extract(file.getFileExt(), bytes).stream()
                    .map(DocumentTextExtractor.SourceText::text).reduce((a, b) -> a + "\n" + b).orElse("");
            Matcher name = DOC_NAME.matcher(text);
            if (name.find()) result.setDocName(name.group(1).trim());
            Matcher no = DOC_NO.matcher(text);
            if (no.find()) result.setDocNo(no.group(1).trim());
            Matcher date = DATE.matcher(text);
            if (date.find()) result.setEffectiveDate(normalizeDate(date.group(1)));
            suggestCategory(text, result);
            result.setMessage("识别结果为建议，请核对后再保存；未识别出的字段可手动填写。");
        } catch (RuntimeException ex) {
            result.setMessage("文件已上传，但暂不支持识别该文件内容。请手动填写文档信息。");
        } catch (Exception ex) {
            result.setMessage("文件已上传，但内容读取失败。请手动填写文档信息。");
        } finally {
            if (temp != null) try { Files.deleteIfExists(temp); } catch (Exception ignored) { }
        }
        return result;
    }

    private String nameFromFile(String name) {
        if (name == null) return null;
        int dot = name.lastIndexOf('.');
        String value = dot > 0 ? name.substring(0, dot) : name;
        return value.isBlank() ? null : value.substring(0, Math.min(value.length(), 255));
    }

    private String normalizeDate(String value) {
        String normalized = value.replace('年', '-').replace('月', '-').replace("日", "")
                .replace('/', '-').replace('.', '-');
        String[] parts = normalized.split("-");
        if (parts.length != 3) return null;
        try { return LocalDate.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])).toString(); }
        catch (RuntimeException ex) { return null; }
    }

    private void suggestCategory(String text, ContentRecognitionVo result) {
        String lower = text.toLowerCase(Locale.ROOT);
        List<DocCategory> categories = categoryMapper.selectList(Wrappers.<DocCategory>lambdaQuery()
                .eq(DocCategory::getStatus, 1));
        categories.stream().filter(c -> c.getCategoryName() != null && lower.contains(c.getCategoryName().toLowerCase(Locale.ROOT)))
                .max(Comparator.comparingInt(c -> c.getCategoryName().length()))
                .ifPresent(c -> { result.setSuggestedCategoryId(c.getId()); result.setSuggestedCategoryName(c.getCategoryName()); });
    }
}
