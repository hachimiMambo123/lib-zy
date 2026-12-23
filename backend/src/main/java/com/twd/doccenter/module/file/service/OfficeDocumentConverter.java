package com.twd.doccenter.module.file.service;

import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.OfficePreviewProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Slf4j
@Component
@RequiredArgsConstructor
public class OfficeDocumentConverter {
    private final OfficePreviewProperties properties;

    public Path convertToPdf(Path source, String extension) {
        Path work = null;
        Process process = null;
        try {
            if (!Files.isRegularFile(source) || Files.size(source) <= 0
                    || Files.size(source) > properties.getMaxInputMb() * 1024L * 1024L) {
                throw new BizException("文件为空或超过 Office 预览大小限制，请下载后查看");
            }
            work = Files.createTempDirectory("office-preview-" + UUID.randomUUID() + "-");
            Path input = work.resolve("source." + extension.toLowerCase(Locale.ROOT));
            Files.copy(source, input);
            Path out = Files.createDirectory(work.resolve("out"));
            Path profile = Files.createDirectory(work.resolve("profile"));
            ProcessBuilder builder = new ProcessBuilder(properties.getExecutable(), "--headless", "--nologo",
                    "--nodefault", "--nolockcheck", "-env:UserInstallation=" + profile.toUri(),
                    "--convert-to", "pdf", "--outdir", out.toString(), input.toString());
            builder.redirectErrorStream(true);
            builder.redirectOutput(work.resolve("converter.log").toFile());
            process = builder.start();
            if (!process.waitFor(properties.getTimeoutSeconds(), TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new BizException("Office 文档转换超时，请下载后查看");
            }
            Path pdf = out.resolve("source.pdf");
            if (process.exitValue() != 0 || !Files.isRegularFile(pdf)) {
                throw new BizException("Office 文档转换失败，请确认文件有效后下载查看");
            }
            long size = Files.size(pdf);
            if (size < 5 || size > properties.getMaxOutputMb() * 1024L * 1024L) {
                throw new BizException("转换后的 PDF 无效或超过预览大小限制，请下载原文件查看");
            }
            byte[] signature = new byte[5];
            try (var inputStream = Files.newInputStream(pdf)) {
                if (!java.util.Arrays.equals(inputStream.readNBytes(5), "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII))) {
                    throw new BizException("Office 文档转换结果无效，请下载原文件查看");
                }
            }
            Path result = Files.createTempFile("office-preview-result-", ".pdf");
            Files.copy(pdf, result, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return result;
        } catch (BizException ex) {
            throw ex;
        } catch (IOException ex) {
            log.warn("Office 转 PDF 不可用：{}", ex.toString());
            throw new BizException("Office 在线预览服务暂不可用，请下载后查看");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            if (process != null) process.destroyForcibly();
            throw new BizException("Office 文档转换已中断，请下载后查看");
        } finally {
            deleteTree(work);
        }
    }

    private void deleteTree(Path path) {
        if (path == null) return;
        try (Stream<Path> paths = Files.walk(path)) {
            paths.sorted(Comparator.reverseOrder()).forEach(item -> {
                try { Files.deleteIfExists(item); } catch (IOException ex) { log.warn("Office 临时文件清理失败"); }
            });
        } catch (IOException ex) {
            log.warn("Office 临时目录清理失败");
        }
    }
}
