package br.com.joshuamaia.datashield.cryptography.domain;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Digest helpers built on the Java platform providers. */
public final class Hashing {

    public enum Algorithm {
        SHA_256("SHA-256"), SHA_384("SHA-384"), SHA_512("SHA-512");
        private final String jca;
        Algorithm(String jca) { this.jca = jca; }
    }

    /** Broken algorithms, reachable only from the educational comparison. */
    public enum Legacy {
        MD5("MD5"), SHA_1("SHA-1");
        private final String jca;
        Legacy(String jca) { this.jca = jca; }
    }

    public record Avalanche(String first, String second, int differentBits, int totalBits) {
        public double percentage() { return 100.0 * differentBits / totalBits; }
    }

    private Hashing() { }

    public static String hash(Algorithm algorithm, String value) { return hex(digest(algorithm.jca).digest(utf8(value))); }

    public static String legacy(Legacy algorithm, String value) { return hex(digest(algorithm.jca).digest(utf8(value))); }

    public static String hash(Algorithm algorithm, InputStream content) throws IOException {
        MessageDigest digest = digest(algorithm.jca);
        byte[] buffer = new byte[8192];
        for (int read; (read = content.read(buffer)) >= 0; ) digest.update(buffer, 0, read);
        return hex(digest.digest());
    }

    public static String hmacSha256(byte[] key, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return hex(mac.doFinal(utf8(value)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Constant-time comparison of hexadecimal digests. */
    public static boolean matches(String expected, String actual) {
        return MessageDigest.isEqual(utf8(expected.strip().toLowerCase(java.util.Locale.ROOT)), utf8(actual.toLowerCase(java.util.Locale.ROOT)));
    }

    public static Avalanche avalanche(Algorithm algorithm, String first, String second) {
        byte[] a = digest(algorithm.jca).digest(utf8(first));
        byte[] b = digest(algorithm.jca).digest(utf8(second));
        int bits = 0;
        for (int i = 0; i < a.length; i++) bits += Integer.bitCount((a[i] ^ b[i]) & 0xFF);
        return new Avalanche(hex(a), hex(b), bits, a.length * 8);
    }

    private static MessageDigest digest(String name) {
        try {
            return MessageDigest.getInstance(name);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] utf8(String value) { return value.getBytes(StandardCharsets.UTF_8); }
    private static String hex(byte[] value) { return HexFormat.of().formatHex(value); }
}
