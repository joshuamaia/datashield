package br.com.joshuamaia.datashield.policy.domain;

import br.com.joshuamaia.datashield.shared.domain.*;

import java.util.List;
import java.util.Locale;

/**
 * Declarative predicate: a fixed attribute, a fixed operator and literal values. There is no expression language,
 * hence nothing a policy author writes is ever executed.
 */
public record Condition(Attribute attribute, Operator operator, List<String> values) implements Specification<PolicySubject> {

    public enum Attribute { DATA_TYPE, CATEGORY, CLASSIFICATION, FIELD_NAME, PURPOSE, CONFIDENCE }
    public enum Operator { EQUALS, NOT_EQUALS, IN, CONTAINS, AT_LEAST }

    public Condition {
        if (attribute == null || operator == null || values == null || values.isEmpty() || values.size() > 30
                || values.stream().anyMatch(v -> v == null || v.isBlank() || v.length() > 80)) {
            throw invalid("Every condition needs an attribute, an operator and 1 to 30 values");
        }
        values = List.copyOf(values);
        if (operator != Operator.IN && values.size() > 1) throw invalid("Only IN accepts more than one value");
        if (operator == Operator.CONTAINS && attribute != Attribute.FIELD_NAME) throw invalid("CONTAINS applies to FIELD_NAME only");
        if (operator == Operator.AT_LEAST && attribute != Attribute.CONFIDENCE && attribute != Attribute.CLASSIFICATION) {
            throw invalid("AT_LEAST applies to CONFIDENCE and CLASSIFICATION only");
        }
        if (attribute == Attribute.CONFIDENCE && operator != Operator.AT_LEAST) throw invalid("CONFIDENCE only supports AT_LEAST");
        try {
            for (String value : values) check(attribute, value);
        } catch (IllegalArgumentException e) {
            throw invalid("Unknown value for " + attribute);
        }
    }

    @Override
    public boolean isSatisfiedBy(PolicySubject s) {
        String actual = switch (attribute) {
            case DATA_TYPE -> s.dataType().name();
            case CATEGORY -> s.dataType().category().name();
            case CLASSIFICATION -> s.classification().name();
            case FIELD_NAME -> normalize(s.fieldName());
            case PURPOSE -> s.purpose() == null ? "" : s.purpose().name();
            case CONFIDENCE -> String.valueOf(s.confidence());
        };
        return switch (operator) {
            case EQUALS -> actual.equals(literal(values.getFirst()));
            case NOT_EQUALS -> !actual.equals(literal(values.getFirst()));
            case IN -> values.stream().map(this::literal).anyMatch(actual::equals);
            case CONTAINS -> actual.contains(literal(values.getFirst()));
            case AT_LEAST -> attribute == Attribute.CONFIDENCE ? s.confidence() >= Integer.parseInt(values.getFirst())
                    : s.classification().compareTo(ClassificationLevel.valueOf(values.getFirst())) >= 0;
        };
    }

    private String literal(String value) { return attribute == Attribute.FIELD_NAME ? normalize(value) : value; }

    private static String normalize(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[\\s_\\-.]", "");
    }

    private static void check(Attribute attribute, String value) {
        switch (attribute) {
            case DATA_TYPE -> DataType.valueOf(value);
            case CATEGORY -> DataCategory.valueOf(value);
            case CLASSIFICATION -> ClassificationLevel.valueOf(value);
            case PURPOSE -> PolicySubject.Purpose.valueOf(value);
            case CONFIDENCE -> { if (Integer.parseInt(value) < 0 || Integer.parseInt(value) > 100) throw new IllegalArgumentException(); }
            case FIELD_NAME -> { }
        }
    }

    private static DataShieldException invalid(String message) { return DataShieldException.invalid("INVALID_CONDITION", message); }
}
