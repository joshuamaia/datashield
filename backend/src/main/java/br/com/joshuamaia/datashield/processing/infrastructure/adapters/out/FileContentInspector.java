package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.processing.application.ports.out.ContentInspector;
import br.com.joshuamaia.datashield.processing.application.usecases.ProcessingLimits;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.springframework.stereotype.Component;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;

@Component
class FileContentInspector implements ContentInspector {

    private static final int MAX_ENTRIES = 2_000;
    /** Highest expansion accepted for a whole archive; ordinary spreadsheets stay far below it. */
    private static final int MAX_RATIO = 100;
    private static final long RATIO_FLOOR = 1024 * 1024;

    private final long maxExpanded;

    FileContentInspector(ProcessingLimits limits) { this.maxExpanded = limits.maxExpandedSize().toBytes(); }

    @Override
    public void inspect(Path file, FileFormat format) throws IOException {
        byte[] head;
        try (InputStream in = Files.newInputStream(file)) {
            head = in.readNBytes(1024);
        }
        if (executable(head)) throw DataShieldException.invalid("EXECUTABLE_CONTENT", "Executable content is not accepted");
        boolean zip = head.length > 3 && head[0] == 'P' && head[1] == 'K' && head[2] == 3 && head[3] == 4;
        if (format == FileFormat.XLSX) {
            if (!zip) throw mismatch();
            inspectArchive(file);
            return;
        }
        if (zip) throw mismatch();
        for (byte b : head) if (b == 0) throw DataShieldException.invalid("BINARY_CONTENT", "The file is not plain text");
        String start = new String(head, StandardCharsets.UTF_8).replace("\uFEFF", "").stripLeading();
        if (format == FileFormat.JSON && !start.isEmpty() && "{[\"-0123456789tfn".indexOf(start.charAt(0)) < 0) throw mismatch();
        if (format == FileFormat.XML && !start.startsWith("<")) throw mismatch();
    }

    /** Inflates the archive with hard limits before any parser touches it: declared sizes can lie. */
    private void inspectArchive(Path file) throws IOException {
        long compressed = Files.size(file);
        long expanded = 0;
        int entries = 0;
        boolean types = false;
        boolean workbook = false;
        byte[] buffer = new byte[16_384];
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                String name = entry.getName().toLowerCase(Locale.ROOT);
                if (++entries > MAX_ENTRIES) throw bomb();
                if (name.contains("..") || name.startsWith("/") || name.contains("\\")) throw DataShieldException.invalid("UNSAFE_ARCHIVE", "The archive has unsafe paths");
                if (name.endsWith("vbaproject.bin") || name.contains("/activex/") || name.contains("/embeddings/")) {
                    throw DataShieldException.invalid("MACROS_NOT_ALLOWED", "Macros and embedded objects are not accepted");
                }
                types |= name.equals("[content_types].xml");
                workbook |= name.equals("xl/workbook.xml");
                for (int read; (read = zip.read(buffer)) >= 0; ) {
                    expanded += read;
                    if (expanded > maxExpanded || expanded > RATIO_FLOOR && expanded / Math.max(1, compressed) > MAX_RATIO) throw bomb();
                }
            }
        } catch (ZipException | IllegalArgumentException e) {
            throw new IOException("Malformed archive");
        }
        if (!types || !workbook) throw mismatch();
    }

    private static boolean executable(byte[] h) {
        return starts(h, 'M', 'Z') || starts(h, 0x7F, 'E', 'L', 'F') || starts(h, '#', '!') || starts(h, 0xCA, 0xFE, 0xBA, 0xBE)
                || starts(h, 0xCF, 0xFA, 0xED, 0xFE) || starts(h, 0xFE, 0xED, 0xFA);
    }

    private static boolean starts(byte[] head, int... magic) {
        if (head.length < magic.length) return false;
        for (int i = 0; i < magic.length; i++) if ((head[i] & 0xFF) != magic[i]) return false;
        return true;
    }

    private static DataShieldException mismatch() { return DataShieldException.invalid("CONTENT_MISMATCH", "The content does not match the file extension"); }

    private static DataShieldException bomb() { return DataShieldException.invalid("ARCHIVE_TOO_LARGE", "The archive expands beyond the accepted limit"); }
}
