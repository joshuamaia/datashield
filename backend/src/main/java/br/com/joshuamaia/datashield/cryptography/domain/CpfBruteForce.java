package br.com.joshuamaia.datashield.cryptography.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Shows why hashing a low-entropy identifier is not anonymisation: with the first three digits known there are only
 * one million candidates, and the check digits are computed instead of guessed.
 */
public final class CpfBruteForce {

    public record Result(boolean recovered, long attempts, long elapsedNanos, double fullSpaceSeconds) { }

    private static final int CANDIDATES = 1_000_000;
    private static final double FULL_SPACE = 1_000_000_000d;

    private CpfBruteForce() { }

    /** @param cpf valid synthetic CPF with 11 digits; only its hash and its first three digits are used by the search */
    public static Result run(String cpf) {
        MessageDigest sha = sha256();
        byte[] target = sha.digest(cpf.getBytes(StandardCharsets.US_ASCII));
        byte[] candidate = new byte[11];
        for (int i = 0; i < 3; i++) candidate[i] = (byte) cpf.charAt(i);
        long start = System.nanoTime();
        for (int n = 0; n < CANDIDATES; n++) {
            for (int i = 8, rest = n; i >= 3; i--, rest /= 10) candidate[i] = (byte) ('0' + rest % 10);
            candidate[9] = digit(candidate, 9);
            candidate[10] = digit(candidate, 10);
            if (Arrays.equals(sha.digest(candidate), target)) return result(true, n + 1L, start);
        }
        return result(false, CANDIDATES, start);
    }

    private static Result result(boolean recovered, long attempts, long start) {
        long elapsed = Math.max(1, System.nanoTime() - start);
        return new Result(recovered, attempts, elapsed, elapsed / 1e9 / attempts * FULL_SPACE);
    }

    private static byte digit(byte[] digits, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) sum += (digits[i] - '0') * (length + 1 - i);
        int rest = sum % 11;
        return (byte) ('0' + (rest < 2 ? 0 : 11 - rest));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
