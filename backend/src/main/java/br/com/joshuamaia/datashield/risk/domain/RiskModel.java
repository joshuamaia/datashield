package br.com.joshuamaia.datashield.risk.domain;

import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataCategory;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

import java.util.Map;

/**
 * Parameters of the heuristic model, all between 0 and 1. {@code weights} must add up to 1.
 *
 * @param quantityCap occurrences at which the quantity factor saturates
 * @param volumeCap   records at which the volume factor saturates
 */
public record RiskModel(String version, Map<RiskFactor, Double> weights, Map<DataCategory, Double> categories,
                        Map<ClassificationLevel, Double> levels, Map<Exposure, Double> exposures,
                        Map<ProtectionTechnique, Double> effectiveness, int quantityCap, int volumeCap) {

    public RiskModel {
        requireComplete(weights, RiskFactor.values(), "weights");
        requireComplete(categories, DataCategory.values(), "categories");
        requireComplete(levels, ClassificationLevel.values(), "levels");
        requireComplete(exposures, Exposure.values(), "exposures");
        requireComplete(effectiveness, ProtectionTechnique.values(), "effectiveness");
        double total = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        if (Math.abs(total - 1) > 1e-6) throw new IllegalArgumentException("Risk weights must add up to 1 but were " + total);
        if (quantityCap < 1 || volumeCap < 1) throw new IllegalArgumentException("Risk caps must be positive");
    }

    private static <K> void requireComplete(Map<K, Double> values, K[] keys, String name) {
        for (K key : keys) {
            Double value = values.get(key);
            if (value == null || value < 0 || value > 1) throw new IllegalArgumentException("Risk " + name + "." + key + " must be between 0 and 1");
        }
    }

    public static RiskModel standard() {
        return new RiskModel("1.0",
                Map.of(RiskFactor.CATEGORY, .25, RiskFactor.CLASSIFICATION, .20, RiskFactor.QUANTITY, .15,
                        RiskFactor.VOLUME, .10, RiskFactor.EXPOSURE, .15, RiskFactor.REIDENTIFICATION, .15),
                Map.of(DataCategory.SECRET, 1.0, DataCategory.HEALTH, 1.0, DataCategory.FINANCIAL, .9, DataCategory.IDENTIFIER, .8,
                        DataCategory.CONTACT, .6, DataCategory.LOCATION, .5, DataCategory.CUSTOM, .5, DataCategory.DEMOGRAPHIC, .4, DataCategory.NETWORK, .3),
                Map.of(ClassificationLevel.PUBLIC, .05, ClassificationLevel.INTERNAL, .35, ClassificationLevel.CONFIDENTIAL, .7, ClassificationLevel.RESTRICTED, 1.0),
                Map.of(Exposure.RESTRICTED_ACCESS, .15, Exposure.INTERNAL, .35, Exposure.PARTNER, .7, Exposure.PUBLIC, 1.0),
                Map.of(ProtectionTechnique.NONE, .0, ProtectionTechnique.HASH_SHA256, .3, ProtectionTechnique.MASK_PARTIAL, .6,
                        ProtectionTechnique.GENERALIZE, .65, ProtectionTechnique.PSEUDONYMIZE_HMAC, .75, ProtectionTechnique.TOKENIZE, .85,
                        ProtectionTechnique.SYNTHETIC, .95, ProtectionTechnique.ENCRYPT_AES_GCM, .9, ProtectionTechnique.MASK_FULL, .97, ProtectionTechnique.SUPPRESS, 1.0),
                1_000, 10_000);
    }
}
