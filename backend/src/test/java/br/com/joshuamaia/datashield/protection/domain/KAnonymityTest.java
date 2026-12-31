package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class KAnonymityTest {

    private static final List<Map<String, String>> ROWS = List.of(Map.of("age", "30-40", "zip", "580"), Map.of("age", "30-40", "zip", "580"),
            Map.of("age", "30-40", "zip", "580"), Map.of("age", "50-60", "zip", "580"));

    @Test void measuresTheSmallestGroup() {
        KAnonymity.Report report = KAnonymity.assess(ROWS, List.of("age", "zip"), 3);
        assertThat(report.k()).isEqualTo(1);
        assertThat(report.satisfied()).isFalse();
        assertThat(report.uniqueRecords()).isEqualTo(1);
        assertThat(report.recordsAtRisk()).isEqualTo(1);
        assertThat(report.maxRisk()).isEqualTo(1.0);
        assertThat(report.averageRisk()).isEqualTo(.5);
        assertThat(report.classSizes()).containsExactly(entry(1, 1), entry(3, 1));
    }

    @Test void coarserAttributesRaiseK() { assertThat(KAnonymity.assess(ROWS, List.of("zip"), 3)).satisfies(r -> assertThat(r.k()).isEqualTo(4)); }

    @Test void rejectsUnknownColumns() { assertThatThrownBy(() -> KAnonymity.assess(ROWS, List.of("name"), 2)).isInstanceOf(DataShieldException.class); }
}
