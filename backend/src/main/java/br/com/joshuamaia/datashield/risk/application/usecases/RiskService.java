package br.com.joshuamaia.datashield.risk.application.usecases;

import br.com.joshuamaia.datashield.risk.application.ports.in.AssessRisk;
import br.com.joshuamaia.datashield.risk.application.ports.out.RiskAssessmentRepository;
import br.com.joshuamaia.datashield.risk.domain.*;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class RiskService implements AssessRisk {

    private final RiskModel model;
    private final RiskAssessor assessor;
    private final RiskAssessmentRepository repository;
    private final AuditTrail audit;
    private final Clock clock;

    public RiskService(RiskModel model, RiskAssessmentRepository repository, AuditTrail audit, Clock clock) {
        this.model = model;
        this.assessor = new RiskAssessor(model);
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
    }

    @Override public RiskModel model() { return model; }

    @Override
    public RiskAssessor.Assessment evaluate(List<ExposedData> data, long records, Exposure exposure) {
        return assessor.assess(data, records, exposure);
    }

    @Override
    @Transactional
    public StoredRiskAssessment assess(CurrentUser user, UUID analysisId, List<ExposedData> data, long records, Exposure exposure) {
        RiskAssessor.Assessment result = evaluate(data, records, exposure);
        StoredRiskAssessment saved = repository.save(new StoredRiskAssessment(null, user.id(), analysisId, exposure, records, result, clock.instant()));
        audit.record(AuditTrail.Entry.success(user, "RISK_ASSESSED").processing(saved.id()).with(Map.of(
                "initial", String.valueOf(result.initialScore()), "residual", String.valueOf(result.residualScore()))));
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StoredRiskAssessment> history(CurrentUser user, int page, int size) { return repository.findByOwner(user.id(), page, size); }
}
