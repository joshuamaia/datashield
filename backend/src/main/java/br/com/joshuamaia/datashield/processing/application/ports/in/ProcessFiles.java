package br.com.joshuamaia.datashield.processing.application.ports.in;

import br.com.joshuamaia.datashield.processing.domain.ProcessingJob;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public interface ProcessFiles {
    /** Original values appear masked only. */
    record PreviewRow(int line, int column, String field, DataType type, ProtectionTechnique technique, String original, String result, String policy) { }
    record Download(ProcessingJob job, Path file) { }

    ProcessingJob submit(CurrentUser user, String fileName, InputStream content, ProcessingJob.Settings settings, String correlationId);
    ProcessingJob get(CurrentUser user, UUID id);
    PageResult<ProcessingJob> list(CurrentUser user, int page, int size);
    ProcessingJob cancel(CurrentUser user, UUID id);
    Download download(CurrentUser user, UUID id);
    List<PreviewRow> preview(CurrentUser user, UUID id);
    void delete(CurrentUser user, UUID id);
}
