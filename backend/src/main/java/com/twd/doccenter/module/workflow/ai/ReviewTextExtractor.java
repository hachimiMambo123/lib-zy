package com.twd.doccenter.module.workflow.ai;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.Writer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class ReviewTextExtractor {
    public static final int MAX_BYTES = 10 * 1024 * 1024;
    public static final int MAX_CHARS = 50_000;

    public List<SourceText> extract(String ext, byte[] bytes) {
        if (bytes == null || bytes.length == 0) throw new AiReviewException("文件内容为空，无法生成审核辅助");
        if (bytes.length > MAX_BYTES) throw new AiReviewException("文件超过 10 MiB，暂不支持生成审核辅助");
        try {
            return switch (ext == null ? "" : ext.toLowerCase(Locale.ROOT)) {
                case "pdf" -> extractPdf(bytes);
                case "docx" -> extractDocx(bytes);
                case "txt" -> extractTxt(bytes);
                default -> throw new AiReviewException("暂不支持该文件格式，仅支持 PDF、DOCX 和 UTF-8 TXT");
            };
        } catch (AiReviewException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiReviewException("文件解析失败，无法生成审核辅助");
        }
    }

    private List<SourceText> extractPdf(byte[] bytes) throws Exception {
        List<SourceText> result = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            int total = 0;
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                CappedWriter writer = new CappedWriter(MAX_CHARS - total);
                try {
                    stripper.writeText(document, writer);
                } catch (TextLimitException ex) {
                    throw new AiReviewException("文件提取文本超过 50,000 字符，暂不支持生成审核辅助");
                }
                String text = writer.content();
                if (!text.isBlank()) {
                    add(result, "page:" + page, text);
                    total += text.trim().length();
                }
            }
        }
        return checked(result);
    }

    private static final class CappedWriter extends Writer {
        private final int max;
        private final StringBuilder text = new StringBuilder();
        private CappedWriter(int max) { this.max = max; }
        @Override public void write(char[] chars, int offset, int length) throws IOException {
            if (text.length() + length > max + 1) throw new TextLimitException();
            text.append(chars, offset, length);
        }
        @Override public void flush() { }
        @Override public void close() { }
        private String content() { return text.toString(); }
    }

    private static final class TextLimitException extends IOException { }

    private List<SourceText> extractDocx(byte[] bytes) throws Exception {
        List<SourceText> result = new ArrayList<>();
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            int index = 0;
            for (var paragraph : document.getParagraphs()) {
                index++;
                String text = paragraph.getText();
                if (text != null && !text.isBlank()) {
                    add(result, "paragraph:" + index, text);
                    if (result.stream().mapToInt(item -> item.text().length()).sum() > MAX_CHARS) {
                        throw new AiReviewException("文件提取文本超过 50,000 字符，暂不支持生成审核辅助");
                    }
                }
            }
        }
        return checked(result);
    }

    private List<SourceText> extractTxt(byte[] bytes) throws CharacterCodingException {
        String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        List<SourceText> result = new ArrayList<>();
        String[] lines = text.split("\\R", -1);
        for (int i = 0; i < lines.length; i++) if (!lines[i].isBlank()) add(result, "line:" + (i + 1), lines[i]);
        return checked(result);
    }

    private void add(List<SourceText> result, String location, String text) {
        if (text != null && !text.isBlank()) result.add(new SourceText(location, text.trim()));
    }

    private List<SourceText> checked(List<SourceText> result) {
        int total = result.stream().mapToInt(item -> item.text().length()).sum();
        if (total == 0) throw new AiReviewException("文件未提取到可分析的文本（扫描件暂不支持）");
        if (total > MAX_CHARS) throw new AiReviewException("文件提取文本超过 50,000 字符，暂不支持生成审核辅助");
        return List.copyOf(result);
    }

    public record SourceText(String location, String text) {}
}
