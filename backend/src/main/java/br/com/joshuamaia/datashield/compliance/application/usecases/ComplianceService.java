package br.com.joshuamaia.datashield.compliance.application.usecases;

import br.com.joshuamaia.datashield.compliance.application.ports.in.ManageCompliance;
import br.com.joshuamaia.datashield.compliance.application.ports.out.AutomaticCheck;
import br.com.joshuamaia.datashield.compliance.application.ports.out.ComplianceRepository;
import br.com.joshuamaia.datashield.compliance.domain.*;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class ComplianceService implements ManageCompliance {

    private final ComplianceRepository repository;
    private final Map<String, AutomaticCheck> checks;
    private final AuditTrail audit;
    private final Clock clock;

    public ComplianceService(ComplianceRepository repository, List<AutomaticCheck> checks, AuditTrail audit, Clock clock) {
        this.repository = repository;
        this.checks = checks.stream().collect(Collectors.toMap(AutomaticCheck::key, Function.identity()));
        this.audit = audit;
        this.clock = clock;
    }

    /** Automatic controls are always answered by the platform at the time of the query. */
    @Override @Transactional(readOnly = true)
    public List<ComplianceControl> controls() { return repository.controls().stream().map(this::verify).toList(); }

    private ComplianceControl verify(ComplianceControl control) {
        AutomaticCheck check = control.automatic() ? checks.get(control.checkKey()) : null;
        if (check == null) return control;
        AutomaticCheck.Outcome outcome = check.verify();
        return control.verified(outcome.status(), outcome.evidence());
    }

    @Override
    public ComplianceControl update(CurrentUser user, String code, boolean enabled, ComplianceControl.Status status, String evidence) {
        ComplianceControl current = repository.controls().stream().filter(c -> c.code().equals(code)).findFirst()
                .orElseThrow(() -> DataShieldException.notFound("Control"));
        if (current.automatic() && status != null) {
            throw DataShieldException.conflict("AUTOMATIC_CONTROL", "The status of an automatic control cannot be declared manually");
        }
        ComplianceControl saved = repository.save(current.declare(enabled, status == null ? current.status() : status, evidence, user.username(), clock.instant()));
        audit.record(AuditTrail.Entry.success(user, "COMPLIANCE_CONTROL_UPDATED").with(Map.of("control", code, "status", saved.status().name())));
        return verify(saved);
    }

    @Override
    public ComplianceAssessment assess(CurrentUser user) {
        ComplianceAssessment saved = repository.save(ComplianceAssessment.of(user.id(), controls(), clock.instant()));
        audit.record(AuditTrail.Entry.success(user, "COMPLIANCE_ASSESSED").processing(saved.id()).with(Map.of("score", String.valueOf(saved.score()))));
        return saved;
    }

    @Override @Transactional(readOnly = true)
    public PageResult<ComplianceAssessment> history(int page, int size) { return repository.assessments(page, size); }

    @Override @Transactional(readOnly = true)
    public ComplianceAssessment get(UUID id) { return repository.assessment(id).orElseThrow(() -> DataShieldException.notFound("Assessment")); }
}
