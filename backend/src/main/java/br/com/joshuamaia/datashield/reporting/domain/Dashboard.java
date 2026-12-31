package br.com.joshuamaia.datashield.reporting.domain;

import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Every figure is aggregated from stored analyses. Averages are null when there is nothing to average. */
public record Dashboard(Totals totals, List<Count> byType, List<Count> byLevel, List<Count> techniques, List<Count> jobs,
                        List<Day> timeline, List<Recent> recent) {
    public record Totals(long analyses, long findings, long confirmed, long protectedCount, long records, Double averageInitialRisk, Double averageResidualRisk) { }
    public record Count(String key, long count) { }
    public record Day(LocalDate date, long analyses, long findings, Double initialRisk, Double residualRisk) { }
    public record Recent(UUID id, String source, String label, ClassificationLevel level, int findings, int protectedCount, int initialRisk, int residualRisk, Instant createdAt) { }
}
