package br.com.joshuamaia.datashield.reporting.application.ports.out;

import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.Optional;
import java.util.UUID;

public interface ReportRepository {
    ReportMetadata save(ReportMetadata report);
    PageResult<ReportMetadata> findByOwner(String ownerId, int page, int size);
    Optional<ReportMetadata> findByIdAndOwner(UUID id, String ownerId);
}
