package br.com.joshuamaia.datashield.risk.application.ports.out;

import br.com.joshuamaia.datashield.risk.domain.StoredRiskAssessment;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

public interface RiskAssessmentRepository {
    StoredRiskAssessment save(StoredRiskAssessment assessment);
    PageResult<StoredRiskAssessment> findByOwner(String ownerId, int page, int size);
}
