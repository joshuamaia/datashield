package br.com.joshuamaia.datashield.cryptography.application.ports.in;

import br.com.joshuamaia.datashield.cryptography.application.ports.out.PasswordHasher.Scheme;
import br.com.joshuamaia.datashield.cryptography.domain.CipherAlgorithm;
import br.com.joshuamaia.datashield.cryptography.domain.CpfBruteForce;
import br.com.joshuamaia.datashield.cryptography.domain.Hashing;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;

import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface CryptoLab {
    record KeyInfo(UUID id, CipherAlgorithm algorithm, int keyBits, String publicKeyPem, Instant createdAt, Instant expiresAt) { }
    record CipherResult(CipherAlgorithm algorithm, UUID keyId, int keyBits, String output, int inputBytes, int outputBytes, long elapsedNanos) { }
    record HashResult(String algorithm, String hash, int bits, long elapsedNanos) { }
    record PasswordResult(Scheme scheme, String first, String second, long elapsedNanos) { }
    record Benchmark(String algorithm, int iterations, double averageMicros) { }

    KeyInfo generateKey(CurrentUser user, CipherAlgorithm algorithm);
    List<KeyInfo> keys(CurrentUser user);
    void discardKey(CurrentUser user, UUID id);
    CipherResult encrypt(CurrentUser user, CipherAlgorithm algorithm, UUID keyId, String plaintext);
    CipherResult decrypt(CurrentUser user, CipherAlgorithm algorithm, UUID keyId, String payload);

    HashResult hash(CurrentUser user, Hashing.Algorithm algorithm, String value);
    HashResult hmac(CurrentUser user, String secret, String value);
    List<HashResult> legacy(String value);
    Hashing.Avalanche avalanche(Hashing.Algorithm algorithm, String first, String second);
    HashResult fileHash(CurrentUser user, Hashing.Algorithm algorithm, InputStream content);
    /** Two hashes of the same password, to make the random salt visible. */
    PasswordResult hashPassword(CurrentUser user, Scheme scheme, String password);
    boolean verifyPassword(CurrentUser user, String password, String hash);
    List<Benchmark> benchmark(String value);
    CpfBruteForce.Result bruteForceCpf(CurrentUser user, String cpf);
}
