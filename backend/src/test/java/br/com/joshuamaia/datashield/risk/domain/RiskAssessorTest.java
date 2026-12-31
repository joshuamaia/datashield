package br.com.joshuamaia.datashield.risk.domain;

import br.com.joshuamaia.datashield.shared.domain.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.*;

import static org.assertj.core.api.Assertions.*;

class RiskAssessorTest {

    private final RiskAssessor assessor = new RiskAssessor(RiskModel.standard());

    private static ExposedData data(DataType type, ClassificationLevel level, int n, ProtectionTechnique t) { return new ExposedData(type, level, n, t); }

    @ParameterizedTest @CsvSource({"0,LOW", "25,LOW", "26,MODERATE", "50,MODERATE", "51,HIGH", "75,HIGH", "76,CRITICAL", "100,CRITICAL"})
    void bands(int score, RiskLevel level) { assertThat(RiskLevel.of(score)).isEqualTo(level); }

    @Test void nothingExposedMeansNoRisk() {
        assertThat(assessor.assess(List.of(), 10_000, Exposure.PUBLIC)).satisfies(a -> {
            assertThat(a.initialScore()).isZero();
            assertThat(a.residualScore()).isZero();
            assertThat(a.impacts()).isEmpty();
        });
    }

    @Test void worstCaseReachesTheTop() {
        var a = assessor.assess(List.of(data(DataType.CREDENTIAL, ClassificationLevel.RESTRICTED, 1_000, null), data(DataType.CPF, ClassificationLevel.RESTRICTED, 1_000, null)), 10_000, Exposure.PUBLIC);
        assertThat(a.initialScore()).isEqualTo(100);
        assertThat(a.initialLevel()).isEqualTo(RiskLevel.CRITICAL);
    }

    /** Hand calculation: 100 x (.25x.6 + .20x.7 + .15xln2/ln1001 + .10xln2/ln10001 + .15x.35 + .15x1) = 51.51 */
    @Test void matchesTheDocumentedFormula() {
        assertThat(assessor.assess(List.of(data(DataType.EMAIL, ClassificationLevel.CONFIDENTIAL, 1, null)), 1, Exposure.INTERNAL).initialScore()).isEqualTo(52);
    }

    @Test void factorsAddUpToTheScore() {
        var a = assessor.assess(List.of(data(DataType.EMAIL, ClassificationLevel.CONFIDENTIAL, 40, ProtectionTechnique.MASK_PARTIAL), data(DataType.CEP, ClassificationLevel.INTERNAL, 40, null)), 40, Exposure.PARTNER);
        assertThat(a.factors()).hasSize(RiskFactor.values().length);
        assertThat(a.factors().stream().mapToDouble(RiskAssessor.Factor::initialPoints).sum()).isCloseTo(a.initialScore(), within(1.0));
        assertThat(a.factors().stream().mapToDouble(RiskAssessor.Factor::residualPoints).sum()).isCloseTo(a.residualScore(), within(1.0));
    }

    @ParameterizedTest @EnumSource(ProtectionTechnique.class)
    void protectionNeverIncreasesRisk(ProtectionTechnique technique) {
        Random random = new Random(42);
        for (int i = 0; i < 200; i++) {
            List<ExposedData> set = new ArrayList<>();
            for (int j = 0; j <= random.nextInt(5); j++) {
                set.add(data(DataType.values()[random.nextInt(DataType.values().length)], ClassificationLevel.values()[random.nextInt(4)], random.nextInt(5_000),
                        random.nextBoolean() ? technique : ProtectionTechnique.NONE));
            }
            var a = assessor.assess(set, random.nextInt(50_000), Exposure.values()[random.nextInt(4)]);
            assertThat(a.residualScore()).isBetween(0, a.initialScore());
            assertThat(a.initialScore()).isLessThanOrEqualTo(100);
            assertThat(a.impacts()).allSatisfy(impact -> assertThat(impact.reduction()).isNotNegative());
        }
    }

    @Test void oneForgottenSecretKeepsTheRiskHigh() {
        List<ExposedData> all = List.of(data(DataType.CPF, ClassificationLevel.RESTRICTED, 500, ProtectionTechnique.SUPPRESS), data(DataType.CREDENTIAL, ClassificationLevel.RESTRICTED, 1, null));
        assertThat(assessor.assess(all, 500, Exposure.PUBLIC).residualScore()).isGreaterThan(50);
        assertThat(assessor.assess(all, 500, Exposure.PUBLIC).recommendations()).singleElement().satisfies(r -> assertThat(r.technique()).isEqualTo(ProtectionTechnique.SUPPRESS));
    }

    @Test void quasiIdentifiersAccumulate() {
        var one = assessor.assess(List.of(data(DataType.CEP, ClassificationLevel.INTERNAL, 10, null)), 10, Exposure.INTERNAL);
        var three = assessor.assess(List.of(data(DataType.CEP, ClassificationLevel.INTERNAL, 4, null), data(DataType.AGE, ClassificationLevel.INTERNAL, 3, null),
                data(DataType.DEMOGRAPHIC_ATTRIBUTE, ClassificationLevel.INTERNAL, 3, null)), 10, Exposure.INTERNAL);
        assertThat(three.initialScore()).isGreaterThan(one.initialScore());
    }

    @Test void invalidModelsAreRefused() {
        RiskModel s = RiskModel.standard();
        Map<RiskFactor, Double> weights = new EnumMap<>(s.weights());
        weights.put(RiskFactor.VOLUME, .5);
        assertThatThrownBy(() -> new RiskModel("x", weights, s.categories(), s.levels(), s.exposures(), s.effectiveness(), 1, 1)).hasMessageContaining("add up to 1");
        assertThatThrownBy(() -> new RiskModel("x", s.weights(), s.categories(), s.levels(), Map.of(), s.effectiveness(), 1, 1)).hasMessageContaining("exposures");
        assertThatThrownBy(() -> new RiskModel("x", s.weights(), s.categories(), s.levels(), s.exposures(), s.effectiveness(), 0, 1)).hasMessageContaining("caps");
    }
}
