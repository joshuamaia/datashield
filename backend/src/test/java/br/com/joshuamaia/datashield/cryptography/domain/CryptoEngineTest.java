package br.com.joshuamaia.datashield.cryptography.domain;

import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.security.KeyPair;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

class CryptoEngineTest {

    private static final CryptoEngine ENGINE = new CryptoEngine();
    private static final String TEXT = "conteúdo sintético 🔐";
    private static KeyPair pair;
    private static KeyPair otherPair;
    private final SecretKey key = ENGINE.newAesKey();

    @BeforeAll static void keys() {
        pair = ENGINE.newRsaKeyPair();
        otherPair = ENGINE.newRsaKeyPair();
    }

    /** Flips one bit of the given dot-separated part. */
    private static String tamper(String payload, int part) {
        String[] parts = payload.split("\\.");
        char first = parts[part].charAt(0);
        parts[part] = (first == 'A' ? 'B' : 'A') + parts[part].substring(1);
        return String.join(".", parts);
    }

    private static void assertRefused(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(DataShieldException.class, e -> assertThat(e.code()).isEqualTo("DECRYPTION_FAILED"));
    }

    @Test void aesRoundTrip() {
        assertThat(key.getEncoded()).hasSize(32);
        assertThat(ENGINE.decryptAes(key, ENGINE.encryptAes(key, TEXT))).isEqualTo(TEXT);
    }

    @Test void nonceIsNeverRepeated() {
        Set<String> nonces = new HashSet<>();
        for (int i = 0; i < 5_000; i++) nonces.add(ENGINE.encryptAes(key, "same").split("\\.")[2]);
        assertThat(nonces).hasSize(5_000);
    }

    @Test void tamperedAesIsRefused() {
        String payload = ENGINE.encryptAes(key, TEXT);
        assertRefused(() -> ENGINE.decryptAes(key, tamper(payload, 2)));
        assertRefused(() -> ENGINE.decryptAes(key, tamper(payload, 3)));
        assertRefused(() -> ENGINE.decryptAes(ENGINE.newAesKey(), payload));
        for (String broken : new String[]{"", "v1.aes", "v2" + payload.substring(2), "v1.aes.!.!", "v1.aes.AAAA.AAAA"}) assertRefused(() -> ENGINE.decryptAes(key, broken));
    }

    @Test void rsaRoundTripAndTampering() {
        String payload = ENGINE.encryptRsa(pair.getPublic(), TEXT);
        assertThat(ENGINE.decryptRsa(pair.getPrivate(), payload)).isEqualTo(TEXT);
        assertThat(ENGINE.encryptRsa(pair.getPublic(), TEXT)).isNotEqualTo(payload);
        assertRefused(() -> ENGINE.decryptRsa(pair.getPrivate(), tamper(payload, 2)));
        assertRefused(() -> ENGINE.decryptRsa(otherPair.getPrivate(), payload));
    }

    @Test void rsaExplainsItsLimit() {
        assertThat(ENGINE.encryptRsa(pair.getPublic(), "x".repeat(CryptoEngine.RSA_MAX_PLAINTEXT))).isNotBlank();
        assertThatThrownBy(() -> ENGINE.encryptRsa(pair.getPublic(), "x".repeat(CryptoEngine.RSA_MAX_PLAINTEXT + 1)))
                .isInstanceOfSatisfying(DataShieldException.class, e -> assertThat(e.code()).isEqualTo("RSA_INPUT_TOO_LONG"));
    }

    @Test void hybridHandlesLongTextAndDetectsEveryChange() {
        String text = "texto longo ".repeat(2_000);
        String payload = ENGINE.encryptHybrid(pair.getPublic(), text);
        assertThat(ENGINE.decryptHybrid(pair.getPrivate(), payload)).isEqualTo(text);
        for (int part = 2; part <= 4; part++) {
            int current = part;
            assertRefused(() -> ENGINE.decryptHybrid(pair.getPrivate(), tamper(payload, current)));
        }
    }
}
