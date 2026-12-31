package br.com.joshuamaia.datashield.shared.application;

import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;

import java.util.Map;
import java.util.UUID;

/** Outbound port used by every module to record what happened, never the data it happened to. */
public interface AuditTrail {



    record Entry(CurrentUser user, String operation, AuditOutcome outcome, String correlationId, UUID processingId,
                 String policyVersion, Integer occurrences, Long durationMs, Map<String, String> metadata) {

        public static Entry success(CurrentUser user, String operation) {
            return new Entry(user, operation, AuditOutcome.SUCCESS, null, null, null, null, null, Map.of());
        }
        public Entry processing(UUID id) {
            return new Entry(user, operation, outcome, correlationId, id, policyVersion, occurrences, durationMs, metadata);
        }
        public Entry outcome(AuditOutcome value) {
            return new Entry(user, operation, value, correlationId, processingId, policyVersion, occurrences, durationMs, metadata);
        }
        public Entry correlation(String value) {
            return new Entry(user, operation, outcome, value, processingId, policyVersion, occurrences, durationMs, metadata);
        }
        public Entry policies(String value) {
            return new Entry(user, operation, outcome, correlationId, processingId, value, occurrences, durationMs, metadata);
        }
        public Entry measured(int count, long millis) {
            return new Entry(user, operation, outcome, correlationId, processingId, policyVersion, count, millis, metadata);
        }
        public Entry with(Map<String, String> values) {
            return new Entry(user, operation, outcome, correlationId, processingId, policyVersion, occurrences, durationMs, values);
        }
    }

    void record(Entry entry);
}
