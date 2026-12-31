package br.com.joshuamaia.datashield.protection.domain;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

/**
 * Deterministic pseudonyms with HMAC-SHA256. The key is derived for each owner and data set, so equal values keep
 * the same pseudonym inside a scope and cannot be linked across scopes.
 */
public final class Pseudonymizer {

    private static final String ALGORITHM = "HmacSHA256";
    private final SecretKeySpec key;

    public Pseudonymizer(byte[] masterKey, String scope) {
        if (masterKey.length < 32) throw new IllegalArgumentException("The pseudonymisation key needs at least 256 bits");
        this.key = new SecretKeySpec(hmac(new SecretKeySpec(masterKey, ALGORITHM), "datashield/pseudonym/v1|" + scope), ALGORITHM);
    }

    public String pseudonym(String value) {
        return "PSD-" + HexFormat.of().withUpperCase().formatHex(hmac(key, value.strip()), 0, 8);
    }

    private static byte[] hmac(SecretKeySpec key, String value) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is mandatory in every Java platform", e);
        }
    }
}
