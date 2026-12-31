package br.com.joshuamaia.datashield.processing.application.ports.out;

import br.com.joshuamaia.datashield.processing.domain.Analysis;
import br.com.joshuamaia.datashield.processing.domain.Finding;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnalysisRepository {
    Analysis save(Analysis analysis, List<Finding> findings);
    void update(Analysis analysis, Finding finding);
    Optional<Analysis> findByIdAndOwner(UUID id, String ownerId);
    PageResult<Analysis> findByOwner(String ownerId, int page, int size);
    PageResult<Finding> findings(UUID analysisId, int page, int size);
    List<Finding> allFindings(UUID analysisId);
    void delete(UUID id);
}
