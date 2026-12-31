package br.com.joshuamaia.datashield.risk.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType.Identifiability;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

import java.util.*;
import java.util.function.ToDoubleFunction;

import static br.com.joshuamaia.datashield.shared.domain.DataCategory.SECRET;

/**
 * Explainable heuristic: score = 100 x sum(weight x factor), each factor between 0 and 1. The residual score repeats
 * the calculation after discounting every occurrence by the effectiveness of its protection.
 */
public final class RiskAssessor {

    /** Quasi-identifiers that, together, are treated as identifying as one direct identifier. */
    private static final double QUASI_SATURATION = 4;

    public record Factor(RiskFactor factor, double weight, double initialPoints, double residualPoints) { }
    public record Recommendation(ExposedData data, ProtectionTechnique technique) { }
    /** Residual score if this technique protected everything that is still unprotected. */
    public record Impact(ProtectionTechnique technique, int score, int reduction) { }
    public record Assessment(String modelVersion, int initialScore, RiskLevel initialLevel, int residualScore, RiskLevel residualLevel,
                             List<Factor> factors, List<Recommendation> recommendations, List<Impact> impacts) { }

    private final RiskModel model;

    public RiskAssessor(RiskModel model) { this.model = model; }

    public Assessment assess(List<ExposedData> data, long records, Exposure exposure) {
        List<ExposedData> exposed = data.stream().filter(d -> d.occurrences() > 0).toList();
        Map<RiskFactor, Double> before = factors(exposed, records, exposure, d -> 1);
        Map<RiskFactor, Double> after = factors(exposed, records, exposure, this::remaining);
        List<Factor> explained = Arrays.stream(RiskFactor.values())
                .map(f -> new Factor(f, model.weights().get(f), points(f, before), points(f, after))).toList();
        int initial = score(before);
        int residual = score(after);
        return new Assessment(model.version(), initial, RiskLevel.of(initial), residual, RiskLevel.of(residual), explained,
                recommendations(exposed), impacts(exposed, records, exposure, residual));
    }

    private Map<RiskFactor, Double> factors(List<ExposedData> data, long records, Exposure exposure, ToDoubleFunction<ExposedData> remaining) {
        Map<RiskFactor, Double> values = new EnumMap<>(RiskFactor.class);
        double worst = data.stream().mapToDouble(remaining).max().orElse(0);
        values.put(RiskFactor.CATEGORY, max(data, d -> model.categories().get(d.type().category()) * remaining.applyAsDouble(d)));
        values.put(RiskFactor.CLASSIFICATION, max(data, d -> model.levels().get(d.level()) * remaining.applyAsDouble(d)));
        // Magnitude of the exposure times the share of it that is still readable.
        double occurrences = data.stream().mapToDouble(ExposedData::occurrences).sum();
        double readable = data.stream().mapToDouble(d -> d.occurrences() * remaining.applyAsDouble(d)).sum();
        values.put(RiskFactor.QUANTITY, occurrences == 0 ? 0 : saturate(occurrences, model.quantityCap()) * readable / occurrences);
        // Volume and context only matter while something is still exposed.
        values.put(RiskFactor.VOLUME, data.isEmpty() ? 0 : saturate(Math.max(1, records), model.volumeCap()) * worst);
        values.put(RiskFactor.EXPOSURE, data.isEmpty() ? 0 : model.exposures().get(exposure) * worst);
        values.put(RiskFactor.REIDENTIFICATION, reidentification(data, remaining));
        return values;
    }

    private static double reidentification(List<ExposedData> data, ToDoubleFunction<ExposedData> remaining) {
        double direct = max(data.stream().filter(d -> d.type().identifiability() == Identifiability.DIRECT).toList(), remaining);
        Map<Object, Double> quasi = new HashMap<>();
        data.stream().filter(d -> d.type().identifiability() == Identifiability.QUASI)
                .forEach(d -> quasi.merge(d.type(), remaining.applyAsDouble(d), Math::max));
        return Math.max(direct, Math.min(1, quasi.values().stream().mapToDouble(Double::doubleValue).sum() / QUASI_SATURATION));
    }

    private double remaining(ExposedData data) { return 1 - model.effectiveness().get(data.technique()); }

    private List<Recommendation> recommendations(List<ExposedData> data) {
        return data.stream().filter(d -> remaining(d) > .5)
                .sorted(Comparator.comparingDouble((ExposedData d) -> model.categories().get(d.type().category()) * model.levels().get(d.level())).reversed()
                        .thenComparing(ExposedData::type))
                .map(d -> new Recommendation(d, recommend(d))).toList();
    }

    /** Default advice for each kind of data, also used by the scanner. */
    public static ProtectionTechnique recommend(ExposedData data) {
        if (data.type().category() == SECRET) return ProtectionTechnique.SUPPRESS;
        return switch (data.type()) {
            case CPF, PIX_KEY, HEALTH_DATA -> ProtectionTechnique.MASK_FULL;
            case EMAIL, PHONE -> ProtectionTechnique.PSEUDONYMIZE_HMAC;
            case CREDIT_CARD -> ProtectionTechnique.TOKENIZE;
            case PERSON_NAME, ADDRESS -> ProtectionTechnique.SYNTHETIC;
            case BIRTH_DATE, AGE, CEP, DEMOGRAPHIC_ATTRIBUTE, FINANCIAL_DATA, IP_ADDRESS -> ProtectionTechnique.GENERALIZE;
            default -> ProtectionTechnique.MASK_PARTIAL;
        };
    }

    private List<Impact> impacts(List<ExposedData> data, long records, Exposure exposure, int current) {
        if (data.stream().noneMatch(d -> d.technique() == ProtectionTechnique.NONE)) return List.of();
        return Arrays.stream(ProtectionTechnique.values()).filter(t -> t != ProtectionTechnique.NONE).map(technique -> {
            List<ExposedData> simulated = data.stream().map(d -> d.technique() == ProtectionTechnique.NONE ? d.with(technique) : d).toList();
            int score = score(factors(simulated, records, exposure, this::remaining));
            return new Impact(technique, score, current - score);
        }).sorted(Comparator.comparingInt(Impact::score).thenComparing(Impact::technique)).toList();
    }

    private double points(RiskFactor factor, Map<RiskFactor, Double> values) {
        return Math.round(1000 * model.weights().get(factor) * values.get(factor)) / 10.0;
    }

    private int score(Map<RiskFactor, Double> values) {
        double sum = values.entrySet().stream().mapToDouble(e -> model.weights().get(e.getKey()) * e.getValue()).sum();
        return (int) Math.round(100 * Math.clamp(sum, 0, 1));
    }

    private static double saturate(double amount, int cap) { return Math.min(1, Math.log1p(amount) / Math.log1p(cap)); }

    private static double max(List<ExposedData> data, ToDoubleFunction<ExposedData> value) { return data.stream().mapToDouble(value).max().orElse(0); }
}
