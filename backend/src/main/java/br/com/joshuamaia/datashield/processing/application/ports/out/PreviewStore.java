package br.com.joshuamaia.datashield.processing.application.ports.out;

import br.com.joshuamaia.datashield.processing.application.ports.in.ProcessFiles.PreviewRow;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface PreviewStore {
    void write(Path file, List<PreviewRow> rows) throws IOException;
    List<PreviewRow> read(Path file) throws IOException;
}
