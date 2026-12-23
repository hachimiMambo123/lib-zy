package com.twd.doccenter.module.file.service;

import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.OfficePreviewProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OfficeDocumentConverterTest {
    @TempDir
    Path temp;

    @Test
    void missingLibreOfficeReturnsDownloadGuidance() throws Exception {
        OfficePreviewProperties properties = new OfficePreviewProperties();
        properties.setExecutable(temp.resolve("soffice-not-installed.exe").toString());
        Path source = Files.writeString(temp.resolve("source.docx"), "valid-looking source");

        assertThatThrownBy(() -> new OfficeDocumentConverter(properties).convertToPdf(source, "docx"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("暂不可用")
                .hasMessageContaining("下载");
    }

    @Test
    void rejectsInputLargerThanConfiguredLimitBeforeStartingProcess() throws Exception {
        OfficePreviewProperties properties = new OfficePreviewProperties();
        properties.setMaxInputMb(1);
        properties.setExecutable(temp.resolve("must-not-run.exe").toString());
        Path source = temp.resolve("large.xlsx");
        try (var output = Files.newOutputStream(source)) {
            output.write(new byte[1024 * 1024 + 1]);
        }

        assertThatThrownBy(() -> new OfficeDocumentConverter(properties).convertToPdf(source, "xlsx"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("大小限制");
    }
}
