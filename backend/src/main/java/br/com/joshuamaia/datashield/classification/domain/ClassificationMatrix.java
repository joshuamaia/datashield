package br.com.joshuamaia.datashield.classification.domain;

import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.DataType.Identifiability;
import br.com.joshuamaia.datashield.shared.domain.LocalizedText;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Rule-based classifier. Every answer carries the reason that produced it. */
public final class ClassificationMatrix {

    /** Distinct identifying types that, combined, make a confidential set restricted. */
    static final int AGGREGATION_THRESHOLD = 4;

    public record Suggestion(ClassificationLevel level, LocalizedText justification) { }

    private final Map<DataType, ClassificationRule> rules = new EnumMap<>(DataType.class);

    public ClassificationMatrix(List<ClassificationRule> rules) {
        rules.forEach(rule -> this.rules.put(rule.dataType(), rule));
    }

    public Suggestion classify(DataType type, ClassificationLevel customLevel) {
        if (customLevel != null) {
            return new Suggestion(customLevel, LocalizedText.of("Nível definido pela regra personalizada.", "Level defined by the custom rule."));
        }
        ClassificationRule rule = rules.get(type);
        if (rule == null) {
            return new Suggestion(ClassificationLevel.CONFIDENTIAL, LocalizedText.of(
                    "Sem regra na matriz; aplicado o padrão conservador.", "No matrix rule; the conservative default was applied."));
        }
        return new Suggestion(rule.level(), rule.justification());
    }

    /** Level of a whole data set: the highest individual level, raised when identifying attributes accumulate. */
    public Suggestion classifySet(Collection<DataType> types, ClassificationLevel highest) {
        if (types.isEmpty()) {
            return new Suggestion(ClassificationLevel.PUBLIC, LocalizedText.of(
                    "Nenhuma informação sensível foi identificada pelas regras ativas.", "No sensitive information was identified by the active rules."));
        }
        long identifying = types.stream().distinct().filter(t -> t.identifiability() != Identifiability.NONE).count();
        if (highest == ClassificationLevel.CONFIDENTIAL && identifying >= AGGREGATION_THRESHOLD) {
            return new Suggestion(ClassificationLevel.RESTRICTED, LocalizedText.of(
                    "Elevado para Restrito: " + identifying + " tipos de atributos identificadores aparecem combinados.",
                    "Raised to Restricted: " + identifying + " kinds of identifying attributes appear together."));
        }
        return new Suggestion(highest, LocalizedText.of(
                "Corresponde ao maior nível entre os dados identificados.", "Matches the highest level among the identified data."));
    }
}
