package br.com.joshuamaia.datashield.risk.application.ports.in;

import br.com.joshuamaia.datashield.risk.domain.*;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.List;
import java.util.UUID;

public interface AssessRisk {
    RiskModel model();
    /** Pure calculation, without persistence. */
    RiskAssessor.Assessment evaluate(List<ExposedData> data, long records, Exposure exposure);
    StoredRiskAssessment assess(CurrentUser user, UUID analysisId, List<ExposedData> data, long records, Exposure exposure);
    PageResult<StoredRiskAssessment> history(CurrentUser user, int page, int size);
}
