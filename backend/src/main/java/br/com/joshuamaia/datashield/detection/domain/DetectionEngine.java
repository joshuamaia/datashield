package br.com.joshuamaia.datashield.detection.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Runs every detector over a unit and keeps the best explanation for each span. The result is deterministic:
 * higher confidence first, then the longer span, then the earlier position, then the rule id.
 */
public final class DetectionEngine {

    private static final Comparator<Detection> BEST_FIRST = Comparator.comparingInt(Detection::confidence).reversed()
            .thenComparing(Comparator.comparingInt(Detection::length).reversed())
            .thenComparingInt(Detection::start).thenComparing(Detection::ruleId);

    private final List<Detector> detectors;

    public DetectionEngine(List<Detector> detectors) { this.detectors = List.copyOf(detectors); }

    /** Engine extended with user rules; the original instance is left untouched. */
    public DetectionEngine with(List<? extends Detector> extra) {
        List<Detector> all = new ArrayList<>(detectors);
        all.addAll(extra);
        return new DetectionEngine(all);
    }

    public List<Detection> scan(ScanUnit unit) {
        if (unit.text() == null || unit.text().isBlank()) return List.of();
        List<Detection> candidates = new ArrayList<>();
        for (Detector detector : detectors) candidates.addAll(detector.detect(unit));
        candidates.sort(BEST_FIRST);
        List<Detection> accepted = new ArrayList<>();
        for (Detection candidate : candidates) {
            if (accepted.stream().noneMatch(candidate::overlaps)) accepted.add(candidate);
        }
        accepted.sort(Comparator.comparingInt(Detection::start));
        return accepted;
    }
}
