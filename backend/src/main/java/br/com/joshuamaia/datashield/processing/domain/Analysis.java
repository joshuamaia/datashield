package br.com.joshuamaia.datashield.processing.domain;

import br.com.joshuamaia.datashield.shared.domain.*;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Result of one analysis, made only of counters and classifications. */
public record Analysis(UUID id, String ownerId, Source source, String label, FileFormat format, long records,
                       ClassificationLevel level, LocalizedText justification, Summary summary, String correlationId,
                       long durationMs, Instant createdAt) {

    public enum Source { TEXT, FILE }

    public record Summary(int total, int confirmed, int possible, int protectedCount, Map<DataType, Integer> byType,
                          Map<ClassificationLevel, Integer> byLevel, Map<ProtectionTechnique, Integer> techniques,
                          int initialRisk, int residualRisk) { }

    public Analysis reclassified(ClassificationLevel newLevel, LocalizedText reason, Map<ClassificationLevel, Integer> levels) {
        Summary s = summary;
        return new Analysis(id, ownerId, source, label, format, records, newLevel, reason, new Summary(s.total(), s.confirmed(), s.possible(),
                s.protectedCount(), s.byType(), levels, s.techniques(), s.initialRisk(), s.residualRisk()), correlationId, durationMs, createdAt);
    }
}
