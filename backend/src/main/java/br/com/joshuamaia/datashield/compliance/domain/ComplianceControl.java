package br.com.joshuamaia.datashield.compliance.domain;

import br.com.joshuamaia.datashield.shared.domain.LocalizedText;

import java.time.Instant;

/** @param checkKey automatic verification that answers this control; null when it is declared by a person */
public record ComplianceControl(String code, Principle principle, LocalizedText title, LocalizedText description, LocalizedText recommendation,
                                String references, String feature, String checkKey, boolean enabled, Status status, String evidence,
                                String updatedBy, Instant updatedAt, long version) {

    public enum Principle { PURPOSE, NECESSITY, MINIMIZATION, SECURITY, PREVENTION, RETENTION, TRANSPARENCY, ACCOUNTABILITY, DATA_SUBJECT_RIGHTS, PRIVACY_BY_DESIGN }
    public enum Status { NOT_ASSESSED, NOT_IMPLEMENTED, PARTIAL, IMPLEMENTED, NOT_APPLICABLE }

    public boolean automatic() { return checkKey != null; }

    public ComplianceControl verified(Status newStatus, String newEvidence) {
        return new ComplianceControl(code, principle, title, description, recommendation, references, feature, checkKey, enabled, newStatus, newEvidence,
                updatedBy, updatedAt, version);
    }

    public ComplianceControl declare(boolean nowEnabled, Status newStatus, String newEvidence, String user, Instant now) {
        return new ComplianceControl(code, principle, title, description, recommendation, references, feature, checkKey, nowEnabled, newStatus, newEvidence,
                user, now, version);
    }
}
