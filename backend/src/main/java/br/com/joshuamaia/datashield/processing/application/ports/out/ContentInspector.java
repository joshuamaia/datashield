package br.com.joshuamaia.datashield.processing.application.ports.out;

import br.com.joshuamaia.datashield.processing.domain.FileFormat;

import java.io.IOException;
import java.nio.file.Path;

/** Rejects files whose real content is unsafe or does not match the extension. */
public interface ContentInspector {
    void inspect(Path file, FileFormat format) throws IOException;
}
