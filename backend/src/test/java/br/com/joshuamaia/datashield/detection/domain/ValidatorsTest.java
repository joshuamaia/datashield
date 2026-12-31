package br.com.joshuamaia.datashield.detection.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ValidatorsTest {

    @ParameterizedTest @ValueSource(strings = {"123.456.789-09", "12345678909", "111.444.777-35", "000.000.001-91"})
    void acceptsValidCpf(String value) { assertThat(Validators.cpf(value)).isTrue(); }

    @ParameterizedTest @ValueSource(strings = {"123.456.789-00", "111.111.111-11", "123", "", "123.456.789-19"})
    void rejectsInvalidCpf(String value) { assertThat(Validators.cpf(value)).isFalse(); }

    // 12.ABC.345/01DE-35 is the example published by the Brazilian tax authority for the alphanumeric format.
    @ParameterizedTest @ValueSource(strings = {"11.222.333/0001-81", "11222333000181", "12.ABC.345/01DE-35", "12ABC34501DE35"})
    void acceptsNumericAndAlphanumericCnpj(String value) { assertThat(Validators.cnpj(value)).isTrue(); }

    @ParameterizedTest @ValueSource(strings = {"11.222.333/0001-82", "12.ABC.345/01DE-36", "00.000.000/0000-00", "12.ABC.345/01DE-3X", "1"})
    void rejectsInvalidCnpj(String value) { assertThat(Validators.cnpj(value)).isFalse(); }

    @ParameterizedTest @ValueSource(strings = {"4111 1111 1111 1111", "5555-5555-5555-4444", "378282246310005"})
    void acceptsCardsThatPassLuhn(String value) { assertThat(Validators.luhn(value)).isTrue(); }

    @ParameterizedTest @ValueSource(strings = {"4111 1111 1111 1112", "0000000000000000", "411111"})
    void rejectsCardsThatFailLuhn(String value) { assertThat(Validators.luhn(value)).isFalse(); }

    @Test void entropyGrowsWithVariety() {
        assertThat(Validators.entropy("aaaaaaaa")).isZero();
        assertThat(Validators.entropy("abcdefgh")).isEqualTo(3.0);
    }
}
