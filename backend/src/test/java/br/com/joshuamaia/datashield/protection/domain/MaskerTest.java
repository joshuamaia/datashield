package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.protection.domain.MaskingConfig.Mode;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

class MaskerTest {

    @ParameterizedTest @CsvSource(textBlock = """
            CPF,          123.456.789-00,          ***.***.789-**
            EMAIL,        usuario@example.com,     u******@example.com
            EMAIL,        a@example.com,           *@example.com
            PHONE,        (83) 99999-0000,         (**) *****-****
            CREDIT_CARD,  4111 1111 1111 1111,     **** **** **** 1111
            CEP,          58000-000,               580**-***
            PERSON_NAME,  Pessoa Exemplo,          P***** E******
            IP_ADDRESS,   192.0.2.10,              192.0.*.**
            CREDENTIAL,   s3cret-pass,             ******-****
            PIX_KEY,      maria@example.com,       m****@example.com
            """)
    void followsTheConventionOfTheType(DataType type, String value, String expected) { assertThat(Masker.partial(value, type)).isEqualTo(expected); }

    private static String mask(String value, Mode mode, int start, int end, String positions, char c, boolean format) {
        return Masker.mask(value, null, new MaskingConfig(mode, start, end, positions, c, format));
    }

    @Test void configurableModes() {
        assertThat(mask("AB-1234", Mode.FULL, 0, 0, null, '*', true)).isEqualTo("**-****");
        assertThat(mask("AB-1234", Mode.FULL, 0, 0, null, '#', false)).isEqualTo("#######");
        assertThat(mask("AB-1234", Mode.KEEP_PREFIX, 2, 0, null, '*', true)).isEqualTo("AB-****");
        assertThat(mask("AB-1234", Mode.KEEP_SUFFIX, 0, 2, null, '*', true)).isEqualTo("**-**34");
        assertThat(mask("AB-1234", Mode.KEEP_BOTH, 1, 1, null, '*', true)).isEqualTo("A*-***4");
        assertThat(mask("ABCDEF", Mode.POSITIONS, 0, 0, "1-2,5", '*', true)).isEqualTo("**CD*F");
    }

    @Test void neverLeavesTheWholeValueVisible() {
        assertThat(mask("ABC", Mode.KEEP_PREFIX, 10, 0, null, '*', true)).isEqualTo("***");
        assertThat(mask("ABC", Mode.KEEP_SUFFIX, 0, 3, null, '*', true)).isEqualTo("***");
        assertThat(mask("ABC", Mode.KEEP_BOTH, 2, 2, null, '*', true)).isEqualTo("***");
    }

    @ParameterizedTest @ValueSource(strings = {"", "a", "3-1", "0", "1-99999", "1,,2"})
    void rejectsInvalidPositions(String positions) {
        assertThatThrownBy(() -> new MaskingConfig(Mode.POSITIONS, 0, 0, positions, '*', true)).isInstanceOf(DataShieldException.class);
    }

    @Test void rejectsMaskCharacterThatLooksLikeData() {
        assertThatThrownBy(() -> new MaskingConfig(Mode.FULL, 0, 0, null, '0', true)).isInstanceOf(DataShieldException.class);
    }
}
