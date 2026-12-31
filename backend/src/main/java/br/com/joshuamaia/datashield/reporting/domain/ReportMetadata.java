package br.com.joshuamaia.datashield.reporting.domain;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Only the recipe of the report is stored; its content is rebuilt from current metadata at each download. */
public record ReportMetadata(UUID id, String ownerId, Type type, Format format, boolean english, String title,
                             Map<String, String> parameters, Instant createdAt) {
    public enum Type { CONSOLIDATED, ANALYSIS, COMPARISON, COMPLIANCE }
    public enum Format {
        CSV("text/csv"), PDF("application/pdf"), JSON("application/json");
        private final String mediaType;
        Format(String mediaType) { this.mediaType = mediaType; }
        public String mediaType() { return mediaType; }
    }
}
