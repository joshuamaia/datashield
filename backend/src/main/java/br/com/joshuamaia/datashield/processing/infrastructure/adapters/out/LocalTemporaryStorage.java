package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.processing.application.ports.out.TemporaryStorage;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.UUID;
import java.util.stream.Stream;

/** Layout: root / UUID derived from the owner / job id / fixed names. No path segment comes from the user. */
@Component
class LocalTemporaryStorage implements TemporaryStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalTemporaryStorage.class);
    private final Path root;

    LocalTemporaryStorage(@Value("${datashield.storage.path}") Path root) throws IOException {
        this.root = root.toAbsolutePath().normalize();
        createPrivate(this.root);
    }

    @Override
    public long storeInput(String ownerId, UUID jobId, InputStream content, long maxBytes) throws IOException {
        createPrivate(directory(ownerId, jobId));
        long total = 0;
        byte[] buffer = new byte[16_384];
        try (OutputStream out = Files.newOutputStream(input(ownerId, jobId), StandardOpenOption.CREATE_NEW)) {
            for (int read; (read = content.read(buffer)) >= 0; ) {
                total += read;
                if (total > maxBytes) throw new DataShieldException(DataShieldException.Kind.TOO_LARGE, "FILE_TOO_LARGE", "The file exceeds the size limit");
                out.write(buffer, 0, read);
            }
        }
        return total;
    }

    @Override public Path input(String ownerId, UUID jobId) { return directory(ownerId, jobId).resolve("input.bin"); }
    @Override public Path output(String ownerId, UUID jobId) { return directory(ownerId, jobId).resolve("output.bin"); }
    @Override public Path preview(String ownerId, UUID jobId) { return directory(ownerId, jobId).resolve("preview.json"); }

    @Override
    public void deleteInput(String ownerId, UUID jobId) { delete(input(ownerId, jobId)); }

    @Override
    public void deleteAll(String ownerId, UUID jobId) {
        Path directory = directory(ownerId, jobId);
        if (!Files.isDirectory(directory)) return;
        try (Stream<Path> files = Files.list(directory)) {
            files.toList().forEach(LocalTemporaryStorage::delete);
        } catch (IOException e) {
            log.warn("Temporary directory of job {} could not be listed", jobId);
        }
        delete(directory);
    }

    private Path directory(String ownerId, UUID jobId) {
        return root.resolve(UUID.nameUUIDFromBytes(ownerId.getBytes(StandardCharsets.UTF_8)).toString()).resolve(jobId.toString());
    }

    private static void createPrivate(Path directory) throws IOException {
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.createDirectories(directory, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        } else {
            Files.createDirectories(directory);
        }
    }

    private static void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("A temporary file could not be removed yet: {}", path.getFileName());
        }
    }
}
