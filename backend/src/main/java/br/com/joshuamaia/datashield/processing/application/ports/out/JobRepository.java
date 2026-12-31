package br.com.joshuamaia.datashield.processing.application.ports.out;

import br.com.joshuamaia.datashield.processing.domain.ProcessingJob;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobRepository {
    ProcessingJob save(ProcessingJob job);
    Optional<ProcessingJob> findByIdAndOwner(UUID id, String ownerId);
    PageResult<ProcessingJob> findByOwner(String ownerId, int page, int size);
    long countActive(String ownerId);
    List<ProcessingJob> findUnfinished();
    List<ProcessingJob> findExpired(Instant now);
    void delete(UUID id);
}
