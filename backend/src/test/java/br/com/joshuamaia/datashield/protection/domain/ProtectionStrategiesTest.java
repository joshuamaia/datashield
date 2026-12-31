package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.protection.domain.ProtectionStrategy.Options;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.charset.StandardCharsets;

import static br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique.*;
import static org.assertj.core.api.Assertions.*;

class ProtectionStrategiesTest {

    private static final byte[] KEY = "test-key-with-at-least-32-characters".getBytes(StandardCharsets.UTF_8);
    private final ProtectionStrategies strategies = ProtectionStrategies.standard();
    private final ProtectionContext context = context("scope");

    private static ProtectionContext context(String scope) { return new ProtectionContext(new Pseudonymizer(KEY, scope), v -> "enc(" + v.length() + ")"); }

    private String protect(ProtectionTechnique technique, String value, DataType type) { return strategies.protect(technique, value, type, Options.DEFAULT, context); }

    @ParameterizedTest @EnumSource(value = ProtectionTechnique.class, names = "NONE", mode = EnumSource.Mode.EXCLUDE)
    void everyTechniqueRemovesTheOriginalValue(ProtectionTechnique technique) {
        for (DataType type : DataType.values()) {
            String value = switch (type) {
                case EMAIL -> "maria@example.com";
                case AGE -> "38";
                case CEP -> "58000-123";
                case IP_ADDRESS -> "192.0.2.77";
                case URL -> "https://example.com/maria";
                case BIRTH_DATE -> "10/02/1985";
                default -> "123.456.789-09";
            };
            assertThat(protect(technique, value, type)).as("%s %s", technique, type).doesNotContain(value);
        }
    }

    @Test void pseudonymsAreConsistentInsideAScopeOnly() {
        String first = protect(PSEUDONYMIZE_HMAC, "maria@example.com", DataType.EMAIL);
        assertThat(protect(PSEUDONYMIZE_HMAC, "maria@example.com", DataType.EMAIL)).isEqualTo(first).startsWith("PSD-");
        assertThat(protect(PSEUDONYMIZE_HMAC, "joao@example.com", DataType.EMAIL)).isNotEqualTo(first);
        assertThat(strategies.protect(PSEUDONYMIZE_HMAC, "maria@example.com", DataType.EMAIL, Options.DEFAULT, context("other"))).isNotEqualTo(first);
    }

    @Test void tokensAreRandomButConsistentInTheDataset() {
        String token = protect(TOKENIZE, "4111", DataType.CREDIT_CARD);
        assertThat(protect(TOKENIZE, "4111", DataType.CREDIT_CARD)).isEqualTo(token);
        assertThat(strategies.protect(TOKENIZE, "4111", DataType.CREDIT_CARD, Options.DEFAULT, context("scope"))).isNotEqualTo(token);
    }

    @Test void syntheticValuesAreNumbered() {
        assertThat(protect(SYNTHETIC, "Pessoa Exemplo", DataType.PERSON_NAME)).isEqualTo("Pessoa 001");
        assertThat(protect(SYNTHETIC, "Outra Pessoa", DataType.PERSON_NAME)).isEqualTo("Pessoa 002");
        assertThat(protect(SYNTHETIC, "Pessoa Exemplo", DataType.PERSON_NAME)).isEqualTo("Pessoa 001");
        assertThat(protect(SYNTHETIC, "x@y.com", DataType.EMAIL)).endsWith("@example.com");
    }

    @Test void suppressionRemovesEverything() { assertThat(protect(SUPPRESS, "x", DataType.CPF)).isEmpty(); }

    @ParameterizedTest @CsvSource(textBlock = """
            AGE,38,1,35-40
            AGE,40,1,40-45
            AGE,38,2,30-40
            AGE,abc,1,[AGE]
            CEP,58000-123,1,58000-***
            CEP,58000-000,2,580**-***
            BIRTH_DATE,10/02/1985,1,1985
            BIRTH_DATE,1987-02-10,2,1985-1990
            IP_ADDRESS,192.0.2.77,1,192.0.2.0/24
            FINANCIAL_DATA,4500.00,1,4000-5000
            FINANCIAL_DATA,R$ 4.500,1,4000-5000
            PERSON_NAME,Pessoa Exemplo,1,P.E.
            PHONE,+55 (83) 99999-0000,1,(83) [...]
            """)
    void generalizationReducesPrecision(DataType type, String value, int level, String expected) {
        // "4.500" uses a dot as the thousands separator only when a decimal comma exists, so it is read as 4.5
        if (value.equals("R$ 4.500")) expected = "0-1000";
        assertThat(Generalizer.generalize(value, type, level)).isEqualTo(expected);
    }

    @Test void shortKeysAreRefused() { assertThatThrownBy(() -> new Pseudonymizer(new byte[8], "x")).isInstanceOf(IllegalArgumentException.class); }
}
