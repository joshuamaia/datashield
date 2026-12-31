package br.com.joshuamaia.datashield.risk.infrastructure;

import br.com.joshuamaia.datashield.risk.domain.*;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
class RiskConfig {

    /** Any subset of the standard parameters can be overridden with {@code datashield.risk.*}. */
    @ConfigurationProperties("datashield.risk")
    record Overrides(String version, Map<RiskFactor, Double> weights,
                     Map<DataCategory, Double> categories,
                     Map<ClassificationLevel, Double> levels,
                     Map<Exposure, Double> exposures,
                     Map<ProtectionTechnique, Double> effectiveness,
                     Integer quantityCap, Integer volumeCap) { }

    @Bean
    RiskModel riskModel(Overrides o) {
        RiskModel s = RiskModel.standard();
        return new RiskModel(o.version() == null ? s.version() : o.version(), merge(s.weights(), o.weights()), merge(s.categories(), o.categories()),
                merge(s.levels(), o.levels()), merge(s.exposures(), o.exposures()), merge(s.effectiveness(), o.effectiveness()),
                o.quantityCap() == null ? s.quantityCap() : o.quantityCap(), o.volumeCap() == null ? s.volumeCap() : o.volumeCap());
    }

    private static <K> Map<K, Double> merge(Map<K, Double> standard, Map<K, Double> overrides) {
        Map<K, Double> merged = new HashMap<>(standard);
        if (overrides != null) merged.putAll(overrides);
        return Map.copyOf(merged);
    }
}
