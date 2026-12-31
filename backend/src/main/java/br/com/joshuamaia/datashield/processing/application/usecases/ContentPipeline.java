package br.com.joshuamaia.datashield.processing.application.usecases;

import br.com.joshuamaia.datashield.classification.domain.ClassificationMatrix;
import br.com.joshuamaia.datashield.detection.domain.Detection;
import br.com.joshuamaia.datashield.detection.domain.DetectionEngine;
import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.policy.domain.PolicyEngine;
import br.com.joshuamaia.datashield.policy.domain.PolicySubject;
import br.com.joshuamaia.datashield.processing.application.ports.in.ProcessFiles.PreviewRow;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.processing.domain.Finding;
import br.com.joshuamaia.datashield.protection.application.ports.in.ProtectValues;
import br.com.joshuamaia.datashield.protection.domain.*;
import br.com.joshuamaia.datashield.risk.domain.ExposedData;
import br.com.joshuamaia.datashield.risk.domain.RiskAssessor;
import br.com.joshuamaia.datashield.shared.domain.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.*;
import java.util.function.LongConsumer;

/**
 * Two-pass engine shared by text and file processing: the first pass locates and classifies, the second rewrites.
 * One instance handles one document; only positions are kept between the passes.
 */
final class ContentPipeline {

    static final int MAX_FINDINGS = 200_000;
    static final int PREVIEW_ROWS = 50;

    /** Occurrence plus the decision taken about it. */
    static final class Item {
        final Detection detection;
        final int line;
        final int column;
        final String field;
        ClassificationMatrix.Suggestion suggestion;
        ProtectionTechnique recommended;
        ProtectionTechnique applied = ProtectionTechnique.NONE;

        Item(Detection detection, int line, int column, String field) {
            this.detection = detection;
            this.line = line;
            this.column = column;
            this.field = field;
        }
    }

    private final DetectionEngine engine;
    private final DetectionEngine labels;
    private final Map<Long, List<Item>> byUnit = new HashMap<>();
    private final List<Item> items = new ArrayList<>();
    private final Map<String, String> safeNames = new HashMap<>();
    private final Set<String> usedPolicies = new TreeSet<>();
    private final List<PreviewRow> preview = new ArrayList<>();
    private long units;
    private long records;

    /** @param labels engine used to make sure that field names do not carry personal data themselves */
    ContentPipeline(DetectionEngine engine, DetectionEngine labels) {
        this.engine = engine;
        this.labels = labels;
    }

    /** Structural pass: proves that the whole document is well formed and counts its units. */
    static long count(DocumentFormat format, InputStream in, LongConsumer progress) throws IOException {
        long[] total = {0};
        format.read(in, unit -> progress.accept(++total[0]));
        return total[0];
    }

    void scan(DocumentFormat format, InputStream in, LongConsumer progress) throws IOException {
        format.read(in, new DocumentFormat.Visitor() {
            @Override public void record() { records++; }
            @Override public void unit(ScanUnit unit) {
                long index = units++;
                List<Detection> detections = engine.scan(unit);
                if (!detections.isEmpty()) remember(index, unit, detections);
                progress.accept(units);
            }
        });
    }

    /** Replays the document to hand over each value without ever collecting them. */
    void eachValue(DocumentFormat format, InputStream in, java.util.function.BiConsumer<Item, String> consumer) throws IOException {
        long[] index = {0};
        format.read(in, unit -> byUnit.getOrDefault(index[0]++, List.of())
                .forEach(item -> consumer.accept(item, unit.text().substring(item.detection.start(), item.detection.end()))));
    }

    private void remember(long index, ScanUnit unit, List<Detection> detections) {
        if (items.size() + detections.size() > MAX_FINDINGS) {
            throw new DataShieldException(DataShieldException.Kind.LIMIT, "TOO_MANY_FINDINGS", "The content has too many occurrences to be processed at once");
        }
        ScanUnit.Field field = unit.field();
        String name = field == null ? null : safeNames.computeIfAbsent(field.name(), this::safeName);
        // Cells and values report their own position; lines report the exact column inside the line.
        List<Item> found = detections.stream()
                .map(d -> new Item(d, unit.line(), unit.fieldName() == null ? unit.column() + d.start() : unit.column(), name)).toList();
        byUnit.put(index, found);
        items.addAll(found);
    }

    private String safeName(String name) {
        String clean = name.strip();
        return clean.length() > 80 || !labels.scan(ScanUnit.line(1, clean)).isEmpty() ? "" : clean;
    }

    ClassificationMatrix.Suggestion classify(ClassificationMatrix matrix) {
        ClassificationLevel highest = ClassificationLevel.PUBLIC;
        for (Item item : items) {
            item.suggestion = matrix.classify(item.detection.type(), item.detection.customLevel());
            item.recommended = RiskAssessor.recommend(new ExposedData(item.detection.type(), item.suggestion.level(), 1, null));
            highest = highest.max(item.suggestion.level());
        }
        return matrix.classifySet(items.stream().map(i -> i.detection.type()).distinct().toList(), highest);
    }

    void protect(DocumentFormat format, InputStream in, OutputStream out, PolicyEngine policies, PolicySubject.Purpose purpose,
                 boolean protectUnmatched, ProtectValues protection, ProtectionContext context, LongConsumer progress) throws IOException {
        long[] index = {0};
        format.rewrite(in, out, unit -> {
            List<Item> found = byUnit.getOrDefault(index[0]++, List.of());
            progress.accept(index[0]);
            if (found.isEmpty()) return unit.text();
            StringBuilder text = new StringBuilder();
            int cursor = 0;
            for (Item item : found) {
                String original = unit.text().substring(item.detection.start(), item.detection.end());
                text.append(unit.text(), cursor, item.detection.start())
                        .append(apply(item, original, policies, purpose, protectUnmatched, protection, context));
                cursor = item.detection.end();
            }
            return text.append(unit.text(), cursor, unit.text().length()).toString();
        });
    }

    private String apply(Item item, String original, PolicyEngine policies, PolicySubject.Purpose purpose, boolean protectUnmatched,
                         ProtectValues protection, ProtectionContext context) {
        DataType type = item.detection.type();
        Optional<PolicyEngine.Decision> decision = policies.decide(
                new PolicySubject(type, item.suggestion.level(), item.field, purpose, item.detection.confidence()));
        int level = decision.map(d -> d.action().generalizationLevel()).orElse(1);
        item.applied = decision.map(d -> d.action().technique()).orElse(protectUnmatched ? item.recommended : ProtectionTechnique.NONE);
        decision.ifPresent(d -> usedPolicies.add(d.winner().reference()));
        String result = protection.protect(item.applied, original, type, new ProtectionStrategy.Options(MaskingConfig.DEFAULT, level), context);
        if (preview.size() < PREVIEW_ROWS) {
            String masked = Masker.partial(original, type);
            preview.add(new PreviewRow(item.line, item.column, item.field, type, item.applied, masked,
                    item.applied == ProtectionTechnique.NONE ? masked : result, decision.map(d -> d.winner().reference()).orElse(null)));
        }
        return result;
    }

    List<ExposedData> exposedData() {
        record Key(DataType type, ClassificationLevel level, ProtectionTechnique technique) { }
        Map<Key, Integer> groups = new LinkedHashMap<>();
        items.forEach(i -> groups.merge(new Key(i.detection.type(), i.suggestion.level(), i.applied), 1, Integer::sum));
        return groups.entrySet().stream().map(e -> new ExposedData(e.getKey().type(), e.getKey().level(), e.getValue(), e.getKey().technique())).toList();
    }

    Finding toFinding(UUID analysisId, Item i) {
        Detection d = i.detection;
        return new Finding(UUID.randomUUID(), analysisId, d.type(), i.line, i.column, i.field, d.confidence(), d.method(), d.confirmed(), d.ruleId(),
                i.suggestion.level(), i.suggestion.level(), i.recommended, i.applied, null, null, null);
    }

    List<Item> items() { return items; }
    List<PreviewRow> preview() { return preview; }
    long records() { return records; }
    long units() { return units; }
    String policies() { return usedPolicies.isEmpty() ? null : String.join(", ", usedPolicies); }
    int protectedCount() { return (int) items.stream().filter(i -> i.applied != ProtectionTechnique.NONE).count(); }
}
