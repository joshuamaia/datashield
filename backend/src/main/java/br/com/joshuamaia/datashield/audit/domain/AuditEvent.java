package br.com.joshuamaia.datashield.audit.domain;

import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AuditEvent(long sequence, UUID id, Instant occurredAt, String userId, String username, String operation, AuditOutcome outcome,
                         String correlationId, UUID processingId, String policyVersion, Integer occurrences, Long durationMs,
                         Map<String, String> metadata, String previousHash, String hash) {

    AuditEvent sealed(String newHash) {
        return new AuditEvent(sequence, id, occurredAt, userId, username, operation, outcome, correlationId, processingId, policyVersion,
                occurrences, durationMs, metadata, previousHash, newHash);
    }
}
