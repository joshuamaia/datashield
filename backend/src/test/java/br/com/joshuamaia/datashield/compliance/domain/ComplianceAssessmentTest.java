package br.com.joshuamaia.datashield.compliance.domain;

import br.com.joshuamaia.datashield.compliance.domain.ComplianceControl.*;
import br.com.joshuamaia.datashield.shared.domain.LocalizedText;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceAssessmentTest {

    private static ComplianceControl control(String code, boolean enabled, Status status) {
        LocalizedText t = LocalizedText.of("a", "b");
        return new ComplianceControl(code, Principle.SECURITY, t, t, t, "", null, null, enabled, status, null, "x", Instant.EPOCH, 0);
    }

    @Test void scoreIgnoresDisabledAndNotApplicable() {
        ComplianceAssessment a = ComplianceAssessment.of("u", List.of(control("1", true, Status.IMPLEMENTED), control("2", true, Status.PARTIAL), control("3", true, Status.NOT_ASSESSED),
                control("4", true, Status.NOT_APPLICABLE), control("5", false, Status.NOT_IMPLEMENTED)), Instant.EPOCH);
        assertThat(a.score()).isEqualTo(50);
        assertThat(a.gaps()).extracting(ComplianceAssessment.Result::code).containsExactly("2", "3");
    }

    @Test void emptyChecklistHasNoScore() { assertThat(ComplianceAssessment.of("u", List.of(), Instant.EPOCH).score()).isZero(); }
}
