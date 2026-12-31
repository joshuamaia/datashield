package br.com.joshuamaia.datashield.cryptography.domain;

import br.com.joshuamaia.datashield.shared.domain.DataShieldException;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.util.Base64;

/**
 * Orchestrates the primitives of the Java Cryptography Architecture; no algorithm is implemented here.
 * Payloads are versioned: {@code v1.aes.<iv>.<ciphertext+tag>}, {@code v1.rsa.<ciphertext>} and
 * {@code v1.hyb.<wrapped key>.<iv>.<ciphertext+tag>}, each part in Base64URL.
 */
public final class CryptoEngine {

    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    /** 3072-bit modulus minus the two SHA-256 digests and two bytes of OAEP overhead. */
    public static final int RSA_MAX_PLAINTEXT = 3072 / 8 - 2 * 32 - 2;
    private static final OAEPParameterSpec OAEP = new OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);

    private final SecureRandom random = new SecureRandom();

    public SecretKey newAesKey() {
        try {
            KeyGenerator generator = KeyGenerator.getInstance("AES");
            generator.init(256, random);
            return generator.generateKey();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public KeyPair newRsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(CipherAlgorithm.RSA_OAEP_SHA256.keyBits(), random);
            return generator.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public String encryptAes(SecretKey key, String plaintext) {
        return "v1.aes." + seal(key, plaintext, "v1.aes");
    }

    public String decryptAes(SecretKey key, String payload) {
        String[] parts = split(payload, "aes", 4);
        return open(key, parts[2], parts[3], "v1.aes");
    }

    public String encryptRsa(PublicKey key, String plaintext) {
        byte[] input = plaintext.getBytes(StandardCharsets.UTF_8);
        if (input.length > RSA_MAX_PLAINTEXT) {
            throw DataShieldException.invalid("RSA_INPUT_TOO_LONG", "RSA-OAEP accepts up to " + RSA_MAX_PLAINTEXT + " bytes; use hybrid encryption");
        }
        return "v1.rsa." + encode(rsa(Cipher.ENCRYPT_MODE, key, input));
    }

    public String decryptRsa(PrivateKey key, String payload) {
        return new String(rsa(Cipher.DECRYPT_MODE, key, decode(split(payload, "rsa", 3)[2])), StandardCharsets.UTF_8);
    }

    /** A fresh AES key protects the content and RSA protects that key. */
    public String encryptHybrid(PublicKey key, String plaintext) {
        SecretKey contentKey = newAesKey();
        String wrapped = encode(rsa(Cipher.ENCRYPT_MODE, key, contentKey.getEncoded()));
        return "v1.hyb." + wrapped + "." + seal(contentKey, plaintext, "v1.hyb." + wrapped);
    }

    public String decryptHybrid(PrivateKey key, String payload) {
        String[] parts = split(payload, "hyb", 5);
        byte[] contentKey = rsa(Cipher.DECRYPT_MODE, key, decode(parts[2]));
        return open(new SecretKeySpec(contentKey, "AES"), parts[3], parts[4], "v1.hyb." + parts[2]);
    }

    private String seal(SecretKey key, String plaintext, String associatedData) {
        // A new random 96-bit nonce for every message: a nonce is never reused with the same key.
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(associatedData.getBytes(StandardCharsets.US_ASCII));
            return encode(iv) + "." + encode(cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM encryption failed", e);
        }
    }

    private static String open(SecretKey key, String iv, String ciphertext, String associatedData) {
        byte[] nonce = decode(iv);
        if (nonce.length != IV_BYTES) throw undecipherable();
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(associatedData.getBytes(StandardCharsets.US_ASCII));
            return new String(cipher.doFinal(decode(ciphertext)), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw undecipherable();
        }
    }

    private static byte[] rsa(int mode, Key key, byte[] input) {
        try {
            Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
            cipher.init(mode, key, OAEP);
            return cipher.doFinal(input);
        } catch (GeneralSecurityException e) {
            if (mode == Cipher.DECRYPT_MODE) throw undecipherable();
            throw new IllegalStateException("RSA encryption failed", e);
        }
    }

    private static String[] split(String payload, String kind, int size) {
        String[] parts = payload.strip().split("\\.", -1);
        if (parts.length != size || !"v1".equals(parts[0]) || !kind.equals(parts[1])) throw undecipherable();
        return parts;
    }

    /** One message for every cause, so the answer is not an oracle about the key, the padding or the tag. */
    private static DataShieldException undecipherable() {
        return DataShieldException.invalid("DECRYPTION_FAILED", "The content was modified or does not belong to this key");
    }

    private static String encode(byte[] value) { return Base64.getUrlEncoder().withoutPadding().encodeToString(value); }

    private static byte[] decode(String value) {
        try {
            return Base64.getUrlDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            throw undecipherable();
        }
    }
}
