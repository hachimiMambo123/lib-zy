package com.twd.doccenter.module.file.service;

import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.MinioProperties;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 对象存储读写（MinIO）。
 *
 * <p>这一层只做"把字节放进桶里 / 取出来一个短有效期链接"，不掺业务判断：
 * 能不能上传、能不能下载由 {@link FileService} 按权限与配置决定。
 *
 * <p>失败统一转成可以给用户看的 {@link BizException}，底层异常与对象键只进日志——
 * 存储路径与桶名属于运维信息，不往响应体里带。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MinioStorage {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    /** 当前使用的桶名，落库时要与对象一起记下来 */
    public String bucketName() {
        return minioProperties.getBucket();
    }

    /** 预签名链接有效期（分钟） */
    public int presignExpireMinutes() {
        return minioProperties.getPresignExpireMinutes();
    }

    /** 将对象流式写入临时文件，并在超过上限时中止读取。 */
    public long downloadToFile(String bucket, String objectKey, Path target, long maxBytes) {
        try (InputStream input = minioClient.getObject(GetObjectArgs.builder()
                .bucket(bucket).object(objectKey).build());
             var output = Files.newOutputStream(target)) {
            byte[] buffer = new byte[8192];
            long total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) throw new BizException("Office 文件超过预览大小限制，请下载后查看");
                output.write(buffer, 0, read);
            }
            return total;
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("读取对象存储文件失败 objectKey={} 原因={}", objectKey, ex.toString());
            throw new BizException("读取 Office 文件失败，请稍后重试");
        }
    }

    /** 上传本地临时文件到对象存储 */
    public void put(String objectKey, Path file, long size, String contentType) {
        try {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(objectKey)
                    .stream(Files.newInputStream(file), size, -1)
                    .contentType(contentType)
                    .build());
        } catch (Exception ex) {
            log.error("对象存储上传失败 objectKey={} size={} 原因={}", objectKey, size, ex.getMessage(), ex);
            throw new BizException("文件保存失败，请稍后重试");
        }
    }

    /**
     * 删除对象。只用于上传过程中的补偿（数据库写入失败时把已经传上去的对象清掉），
     * 删除失败只记日志：补偿不成功不该盖住原始的失败原因。
     */
    public void removeQuietly(String objectKey) {
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(objectKey)
                    .build());
        } catch (Exception ex) {
            log.warn("对象存储补偿删除失败 objectKey={} 原因={}", objectKey, ex.getMessage());
        }
    }

    /**
     * 生成预签名访问链接。
     *
     * @param attachment true 生成下载链接（{@code Content-Disposition: attachment}，
     *                   浏览器直接存盘并用原始文件名），false 生成在线预览链接（{@code inline}）
     */
    public String presignedGetUrl(String objectKey, String originalFileName, String contentType, boolean attachment) {
        Map<String, String> extraParams = new HashMap<>();
        extraParams.put("response-content-disposition", contentDisposition(originalFileName, attachment));
        String responseContentType = withUtf8Charset(contentType);
        if (responseContentType != null) {
            extraParams.put("response-content-type", responseContentType);
        }
        try {
            return minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(minioProperties.getBucket())
                    .object(objectKey)
                    .expiry(minioProperties.getPresignExpireMinutes(), TimeUnit.MINUTES)
                    .extraQueryParams(extraParams)
                    .build());
        } catch (Exception ex) {
            log.error("生成预签名链接失败 objectKey={} attachment={} 原因={}", objectKey, attachment, ex.getMessage(), ex);
            throw new BizException("获取文件访问链接失败，请稍后重试");
        }
    }

    /**
     * 响应头里的处置方式。文件名按 RFC 5987 用 {@code filename*=UTF-8''} 编码，
     * 中文名与空格才不会在浏览器里变成乱码或被截断。
     */
    private String contentDisposition(String originalFileName, boolean attachment) {
        String type = attachment ? "attachment" : "inline";
        String fileName = (originalFileName == null || originalFileName.isBlank()) ? "file" : originalFileName;
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        return type + "; filename*=UTF-8''" + encoded;
    }

    /**
     * 给文本类响应头补上 UTF-8 字符集。
     *
     * <p>不带字符集的 {@code text/plain} 会让浏览器按本地默认编码（中文 Windows 上是 GBK 系）
     * 解析，中文内容预览时直接变成乱码。文本类一律按 UTF-8 声明——本系统的文本文件都是 UTF-8。
     */
    private String withUtf8Charset(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return null;
        }
        String trimmed = contentType.trim();
        if (trimmed.toLowerCase().startsWith("text/") && !trimmed.toLowerCase().contains("charset")) {
            return trimmed + "; charset=UTF-8";
        }
        return trimmed;
    }
}
