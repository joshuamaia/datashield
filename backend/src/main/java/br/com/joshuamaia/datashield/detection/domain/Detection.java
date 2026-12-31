package br.com.joshuamaia.datashield.detection.domain;

import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataType;

/**
 * Span of a {@link ScanUnit} that looks like sensitive information. It holds positions only: the value is
 * never copied here, so a detection can be logged or persisted without leaking content.
 *
 * @param confirmed true when a validator (check digit, Luhn, structure) accepted the value; false for heuristics
 */
public record Detection(DataType type, int start, int end, int confidence, DetectionMethod method,
                        boolean confirmed, String ruleId, ClassificationLevel customLevel) {

    public Detection {
        if (start < 0 || end <= start) throw new IllegalArgumentException("Invalid span");
        if (confidence < 0 || confidence > 100) throw new IllegalArgumentException("Confidence must be 0..100");
    }

    public static Detection confirmed(DataType type, int start, int end, int confidence, DetectionMethod method, String rule) {
        return new Detection(type, start, end, confidence, method, true, rule, null);
    }

    public static Detection possible(DataType type, int start, int end, int confidence, DetectionMethod method, String rule) {
        return new Detection(type, start, end, confidence, method, false, rule, null);
    }

    boolean overlaps(Detection other) { return start < other.end && other.start < end; }
    int length() { return end - start; }
}
