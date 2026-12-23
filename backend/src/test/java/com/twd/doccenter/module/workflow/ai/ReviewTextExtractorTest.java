package com.twd.doccenter.module.workflow.ai;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReviewTextExtractorTest {
    private final ReviewTextExtractor extractor = new ReviewTextExtractor();

    @Test
    void extractsUtf8TextWithOneBasedLineLocations() {
        var result = extractor.extract("txt", "标题\n  检查尺寸  \n".getBytes(StandardCharsets.UTF_8));
        assertThat(result).containsExactly(
                new ReviewTextExtractor.SourceText("line:1", "标题"),
                new ReviewTextExtractor.SourceText("line:2", "检查尺寸"));
    }

    @Test
    void extractsDocxWithOriginalParagraphNumbers() throws Exception {
        byte[] bytes;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.createParagraph().createRun().setText("第一段");
            doc.createParagraph();
            doc.createParagraph().createRun().setText("第三段");
            doc.write(out);
            bytes = out.toByteArray();
        }
        assertThat(extractor.extract("docx", bytes)).containsExactly(
                new ReviewTextExtractor.SourceText("paragraph:1", "第一段"),
                new ReviewTextExtractor.SourceText("paragraph:3", "第三段"));
    }

    @Test
    void extractsPdfTextWithOneBasedPageLocations() throws Exception {
        byte[] bytes;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (String text : new String[]{"First page evidence", "Second page evidence"}) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                    stream.beginText();
                    stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    stream.newLineAtOffset(40, 700);
                    stream.showText(text);
                    stream.endText();
                }
            }
            doc.save(out);
            bytes = out.toByteArray();
        }
        assertThat(extractor.extract("pdf", bytes)).containsExactly(
                new ReviewTextExtractor.SourceText("page:1", "First page evidence"),
                new ReviewTextExtractor.SourceText("page:2", "Second page evidence"));
    }

    @Test
    void rejectsUnsupportedEmptyInvalidAndOversizedFiles() {
        assertThatThrownBy(() -> extractor.extract("xlsx", "x".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(AiReviewException.class).hasMessageContaining("暂不支持");
        assertThatThrownBy(() -> extractor.extract("txt", new byte[0]))
                .isInstanceOf(AiReviewException.class).hasMessageContaining("为空");
        assertThatThrownBy(() -> extractor.extract("txt", new byte[]{(byte) 0xff}))
                .isInstanceOf(AiReviewException.class).hasMessageContaining("解析失败");
        assertThatThrownBy(() -> extractor.extract("txt", new byte[ReviewTextExtractor.MAX_BYTES + 1]))
                .isInstanceOf(AiReviewException.class).hasMessageContaining("10 MiB");
    }

    @Test
    void rejectsTextOverTheLimitAndImageOnlyPdfLikeEmptyText() {
        byte[] longText = "x".repeat(ReviewTextExtractor.MAX_CHARS + 1).getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> extractor.extract("txt", longText))
                .isInstanceOf(AiReviewException.class).hasMessageContaining("50,000");
        assertThatThrownBy(() -> extractor.extract("txt", " \n\t".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(AiReviewException.class).hasMessageContaining("未提取到");
    }
}
