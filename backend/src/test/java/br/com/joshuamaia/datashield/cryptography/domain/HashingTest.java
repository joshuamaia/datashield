package br.com.joshuamaia.datashield.cryptography.domain;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class HashingTest {

    @Test void matchesPublishedVectors() {
        assertThat(Hashing.hash(Hashing.Algorithm.SHA_256, "abc")).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(Hashing.hash(Hashing.Algorithm.SHA_384, "abc")).startsWith("cb00753f45a35e8bb5a03d699ac65007").hasSize(96);
        assertThat(Hashing.hash(Hashing.Algorithm.SHA_512, "abc")).startsWith("ddaf35a193617abacc417349ae204131").hasSize(128);
        assertThat(Hashing.legacy(Hashing.Legacy.MD5, "abc")).isEqualTo("900150983cd24fb0d6963f7d28e17f72");
        // RFC 4231, test case 2
        assertThat(Hashing.hmacSha256("Jefe".getBytes(StandardCharsets.US_ASCII), "what do ya want for nothing?"))
                .isEqualTo("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843");
    }

    @Test void fileAndTextAgree() throws Exception {
        String text = "x".repeat(20_000);
        assertThat(Hashing.hash(Hashing.Algorithm.SHA_256, new ByteArrayInputStream(text.getBytes()))).isEqualTo(Hashing.hash(Hashing.Algorithm.SHA_256, text));
    }

    @Test void smallChangeFlipsAboutHalfOfTheBits() {
        assertThat(Hashing.avalanche(Hashing.Algorithm.SHA_256, "datashield", "datashielD").percentage()).isBetween(35.0, 65.0);
        assertThat(Hashing.avalanche(Hashing.Algorithm.SHA_256, "a", "a").differentBits()).isZero();
    }

    @Test void comparisonIgnoresCaseAndSpaces() {
        assertThat(Hashing.matches(" ABCD ", "abcd")).isTrue();
        assertThat(Hashing.matches("abce", "abcd")).isFalse();
    }

    @Test void hashedCpfIsRecovered() {
        CpfBruteForce.Result result = CpfBruteForce.run("12345678909");
        assertThat(result.recovered()).isTrue();
        assertThat(result.attempts()).isEqualTo(456_790);
        assertThat(result.fullSpaceSeconds()).isPositive();
    }
}
