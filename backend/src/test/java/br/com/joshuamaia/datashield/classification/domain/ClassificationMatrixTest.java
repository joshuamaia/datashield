package br.com.joshuamaia.datashield.classification.domain;

import br.com.joshuamaia.datashield.shared.domain.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static br.com.joshuamaia.datashield.shared.domain.ClassificationLevel.*;
import static org.assertj.core.api.Assertions.assertThat;

class ClassificationMatrixTest {

    private final ClassificationMatrix matrix = new ClassificationMatrix(List.of(
            new ClassificationRule(DataType.CEP, INTERNAL, LocalizedText.of("motivo", "reason"), "t", Instant.EPOCH, 0)));

    @Test void explainsTheConfiguredLevel() {
        assertThat(matrix.classify(DataType.CEP, null)).isEqualTo(new ClassificationMatrix.Suggestion(INTERNAL, LocalizedText.of("motivo", "reason")));
    }

    @Test void unknownTypeIsConservative() { assertThat(matrix.classify(DataType.CPF, null).level()).isEqualTo(CONFIDENTIAL); }

    @Test void customRuleLevelWins() { assertThat(matrix.classify(DataType.CUSTOM, RESTRICTED).level()).isEqualTo(RESTRICTED); }

    @Test void nothingFoundIsPublic() { assertThat(matrix.classifySet(List.of(), PUBLIC).level()).isEqualTo(PUBLIC); }

    @Test void accumulatedIdentifiersRaiseTheLevel() {
        List<DataType> few = List.of(DataType.PERSON_NAME, DataType.EMAIL, DataType.CEP);
        assertThat(matrix.classifySet(few, CONFIDENTIAL).level()).isEqualTo(CONFIDENTIAL);
        List<DataType> many = List.of(DataType.PERSON_NAME, DataType.EMAIL, DataType.CEP, DataType.PHONE);
        assertThat(matrix.classifySet(many, CONFIDENTIAL).level()).isEqualTo(RESTRICTED);
        assertThat(matrix.classifySet(many, INTERNAL).level()).isEqualTo(INTERNAL);
    }
}
