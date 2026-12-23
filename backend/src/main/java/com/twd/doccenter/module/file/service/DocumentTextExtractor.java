package com.twd.doccenter.module.file.service;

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
public class DocumentTextExtractor {
    public static final int MAX_BYTES = 10 * 1024 * 1024;
    public static final int MAX_CHARS = 50_000;

    public List<SourceText> extract(String ext, byte[] bytes) {
        if (bytes == null || bytes.length == 0) throw new TextExtractionException("文件内容为空，无法建立检索索引");
        if (bytes.length > MAX_BYTES) throw new TextExtractionException("文件超过 10 MiB，暂不支持建立检索索引");
        try {
            return switch (ext == null ? "" : ext.toLowerCase(Locale.ROOT)) {
                case "pdf" -> extractPdf(bytes);
                case "docx" -> extractDocx(bytes);
                case "txt" -> extractTxt(bytes);
                default -> throw new TextExtractionException("暂不支持该文件格式，仅支持 PDF、DOCX 和 UTF-8 TXT");
            };
        } catch (TextExtractionException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new TextExtractionException("文件解析失败，无法建立检索索引");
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
                    throw new TextExtractionException("文件提取文本超过 50,000 字符，暂不支持建立检索索引");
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
            for (var paragraph : paragraphs(document)) {
                index++;
                String text = paragraph.getText();
                if (text != null && !text.isBlank()) {
                    add(result, "paragraph:" + index, text);
                    if (result.stream().mapToInt(item -> item.text().length()).sum() > MAX_CHARS) {
                        throw new TextExtractionException("文件提取文本超过 50,000 字符，暂不支持建立检索索引");
                    }
                }
            }
        }
        return checked(result);
    }

    private List<org.apache.poi.xwpf.usermodel.XWPFParagraph> paragraphs(org.apache.poi.xwpf.usermodel.IBody body) {
        List<org.apache.poi.xwpf.usermodel.XWPFParagraph> result = new ArrayList<>();
        for (var element : body.getBodyElements()) {
            if (element instanceof org.apache.poi.xwpf.usermodel.XWPFParagraph paragraph) result.add(paragraph);
            else if (element instanceof org.apache.poi.xwpf.usermodel.XWPFTable table)
                for (var row : table.getRows()) for (var cell : row.getTableCells()) result.addAll(paragraphs(cell));
        }
        return result;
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
        if (total == 0) throw new TextExtractionException("文件未提取到可检索的文本（扫描件暂不支持）");
        if (total > MAX_CHARS) throw new TextExtractionException("文件提取文本超过 50,000 字符，暂不支持建立检索索引");
        return List.copyOf(result);
    }

    public static class TextExtractionException extends RuntimeException {
        public TextExtractionException(String message) { super(message); }
    }

    public record SourceText(String location, String text) {}
}
