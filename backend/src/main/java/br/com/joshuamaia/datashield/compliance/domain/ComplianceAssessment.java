package br.com.joshuamaia.datashield.compliance.domain;

import br.com.joshuamaia.datashield.compliance.domain.ComplianceControl.Status;
import br.com.joshuamaia.datashield.shared.domain.LocalizedText;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Snapshot of the controls at a moment. The score measures adherence to this checklist, not legal compliance. */
public record ComplianceAssessment(UUID id, String ownerId, int score, List<Result> results, Instant createdAt) {

    public record Result(String code, ComplianceControl.Principle principle, LocalizedText title, boolean automatic, Status status,
                         String evidence, LocalizedText recommendation) {
        public boolean gap() { return status != Status.IMPLEMENTED && status != Status.NOT_APPLICABLE; }
    }

    public static ComplianceAssessment of(String ownerId, List<ComplianceControl> controls, Instant now) {
        List<Result> results = controls.stream().filter(ComplianceControl::enabled)
                .map(c -> new Result(c.code(), c.principle(), c.title(), c.automatic(), c.status(), c.evidence(), c.recommendation())).toList();
        double achieved = results.stream().mapToDouble(r -> switch (r.status()) {
            case IMPLEMENTED -> 1;
            case PARTIAL -> .5;
            default -> 0;
        }).sum();
        long applicable = results.stream().filter(r -> r.status() != Status.NOT_APPLICABLE).count();
        return new ComplianceAssessment(null, ownerId, applicable == 0 ? 0 : (int) Math.round(100 * achieved / applicable), results, now);
    }

    public List<Result> gaps() { return results.stream().filter(Result::gap).toList(); }
}
