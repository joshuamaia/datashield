package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.processing.application.usecases.ProcessingLimits;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.nio.file.*;
import java.time.Duration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.*;

class FileContentInspectorTest {

    @TempDir Path dir;
    private final FileContentInspector inspector = new FileContentInspector(new ProcessingLimits(DataSize.ofMegabytes(10), DataSize.ofMegabytes(20), 1, 1, 1, Duration.ofMinutes(1), Duration.ofMinutes(1)));

    private void assertRefused(byte[] content, FileFormat format, String code) throws IOException {
        Path file = Files.write(dir.resolve("f"), content);
        assertThatThrownBy(() -> inspector.inspect(file, format)).isInstanceOfSatisfying(DataShieldException.class, e -> assertThat(e.code()).isEqualTo(code));
    }

    private byte[] zip(Object... entries) throws IOException {
        var out = new java.io.ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (int i = 0; i < entries.length; i += 2) {
                zip.putNextEntry(new ZipEntry((String) entries[i]));
                zip.write((byte[]) entries[i + 1]);
            }
        }
        return out.toByteArray();
    }

    @Test void executablesAreRefusedWhateverTheExtension() throws IOException {
        assertRefused("MZ\u0090".getBytes("ISO-8859-1"), FileFormat.TXT, "EXECUTABLE_CONTENT");
        assertRefused(new byte[]{0x7F, 'E', 'L', 'F', 1}, FileFormat.CSV, "EXECUTABLE_CONTENT");
        assertRefused("#!/bin/sh\n".getBytes(), FileFormat.TXT, "EXECUTABLE_CONTENT");
    }

    @Test void contentMustMatchTheExtension() throws IOException {
        assertRefused("a,b".getBytes(), FileFormat.XLSX, "CONTENT_MISMATCH");
        assertRefused(zip("a.txt", new byte[1]), FileFormat.CSV, "CONTENT_MISMATCH");
        assertRefused(zip("a.txt", new byte[1]), FileFormat.XLSX, "CONTENT_MISMATCH");
        assertRefused("nome".getBytes(), FileFormat.XML, "CONTENT_MISMATCH");
        assertRefused("<a/>".getBytes(), FileFormat.JSON, "CONTENT_MISMATCH");
        assertRefused(new byte[]{'a', 0, 'b'}, FileFormat.TXT, "BINARY_CONTENT");
    }

    @Test void zipBombIsStoppedEarly() throws IOException {
        byte[] bomb = zip("[Content_Types].xml", new byte[1], "xl/workbook.xml", new byte[30 * 1024 * 1024]);
        assertThat(bomb.length).isLessThan(100_000);
        assertRefused(bomb, FileFormat.XLSX, "ARCHIVE_TOO_LARGE");
    }

    @Test void macrosAndUnsafePathsAreRefused() throws IOException {
        assertRefused(zip("[Content_Types].xml", new byte[1], "xl/workbook.xml", new byte[1], "xl/vbaProject.bin", new byte[1]), FileFormat.XLSX, "MACROS_NOT_ALLOWED");
        assertRefused(zip("../../evil.xml", new byte[1]), FileFormat.XLSX, "UNSAFE_ARCHIVE");
    }

    @Test void ordinaryFilesAreAccepted() throws IOException {
        inspector.inspect(Files.writeString(dir.resolve("a"), "\uFEFF{\"a\":1}"), FileFormat.JSON);
        inspector.inspect(Files.write(dir.resolve("b"), zip("[Content_Types].xml", new byte[10], "xl/workbook.xml", new byte[10])), FileFormat.XLSX);
    }
}
