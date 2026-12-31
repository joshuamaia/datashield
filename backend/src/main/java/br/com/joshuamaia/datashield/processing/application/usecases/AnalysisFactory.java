package br.com.joshuamaia.datashield.processing.application.usecases;

import br.com.joshuamaia.datashield.classification.domain.ClassificationMatrix;
import br.com.joshuamaia.datashield.processing.application.usecases.ContentPipeline.Item;
import br.com.joshuamaia.datashield.processing.domain.Analysis;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.risk.domain.RiskAssessor;
import br.com.joshuamaia.datashield.shared.domain.*;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;

final class AnalysisFactory {

    private AnalysisFactory() { }

    static Analysis create(UUID id, String ownerId, Analysis.Source source, String label, FileFormat format, ContentPipeline pipeline,
                           ClassificationMatrix.Suggestion overall, RiskAssessor.Assessment risk, String correlationId, long durationMs, Instant now) {
        List<Item> items = pipeline.items();
        int confirmed = (int) items.stream().filter(i -> i.detection.confirmed()).count();
        Map<ProtectionTechnique, Integer> techniques = count(items, i -> i.applied, ProtectionTechnique.class);
        techniques.remove(ProtectionTechnique.NONE);
        Analysis.Summary summary = new Analysis.Summary(items.size(), confirmed, items.size() - confirmed, pipeline.protectedCount(),
                count(items, i -> i.detection.type(), DataType.class), count(items, i -> i.suggestion.level(), ClassificationLevel.class),
                techniques, risk.initialScore(), risk.residualScore());
        return new Analysis(id, ownerId, source, label, format, pipeline.records(), overall.level(), overall.justification(), summary, correlationId, durationMs, now);
    }

    static <T, K extends Enum<K>> Map<K, Integer> count(Collection<T> items, Function<T, K> key, Class<K> type) {
        Map<K, Integer> counts = new EnumMap<>(type);
        items.forEach(item -> counts.merge(key.apply(item), 1, Integer::sum));
        return counts;
    }
}
