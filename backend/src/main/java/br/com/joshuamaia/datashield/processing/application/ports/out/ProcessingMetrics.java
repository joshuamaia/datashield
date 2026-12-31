package br.com.joshuamaia.datashield.processing.application.ports.out;

import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.processing.domain.JobStatus;

public interface ProcessingMetrics {
    void active(int delta);
    void finished(FileFormat format, JobStatus status, long millis, int findings);
}
