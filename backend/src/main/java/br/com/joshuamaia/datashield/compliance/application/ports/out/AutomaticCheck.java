package br.com.joshuamaia.datashield.compliance.application.ports.out;

import br.com.joshuamaia.datashield.compliance.domain.ComplianceControl.Status;

/** Verification performed against the running platform. */
public interface AutomaticCheck {
    record Outcome(Status status, String evidence) { }
    String key();
    Outcome verify();
}
