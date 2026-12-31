package br.com.joshuamaia.datashield.cryptography.application.usecases;

import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;
import br.com.joshuamaia.datashield.cryptography.application.ports.in.CryptoLab;
import br.com.joshuamaia.datashield.cryptography.application.ports.in.DatasetCipher;
import br.com.joshuamaia.datashield.cryptography.application.ports.out.KeyVault;
import br.com.joshuamaia.datashield.cryptography.application.ports.out.KeyVault.StoredKey;
import br.com.joshuamaia.datashield.cryptography.application.ports.out.PasswordHasher;
import br.com.joshuamaia.datashield.cryptography.domain.*;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Supplier;

@Service
public class CryptoLabService implements CryptoLab, DatasetCipher {

    private static final int WARM_UP = 2_000;
    private static final int FAST_ITERATIONS = 5_000;
    private static final int SLOW_ITERATIONS = 2;

    private final CryptoEngine engine = new CryptoEngine();
    private final KeyVault vault;
    private final PasswordHasher passwords;
    private final AuditTrail audit;

    public CryptoLabService(KeyVault vault, PasswordHasher passwords, AuditTrail audit) {
        this.vault = vault;
        this.passwords = passwords;
        this.audit = audit;
    }

    @Override
    public KeyInfo generateKey(CurrentUser user, CipherAlgorithm algorithm) {
        StoredKey key = algorithm.usesKeyPair() ? vault.store(user.id(), algorithm, null, engine.newRsaKeyPair())
                : vault.store(user.id(), algorithm, engine.newAesKey(), null);
        audit(user, "CRYPTO_KEY_GENERATED", algorithm.name());
        return info(key);
    }

    @Override public List<KeyInfo> keys(CurrentUser user) { return vault.list(user.id()).stream().map(CryptoLabService::info).toList(); }

    @Override
    public void discardKey(CurrentUser user, UUID id) {
        vault.discard(user.id(), id);
        audit.record(AuditTrail.Entry.success(user, "CRYPTO_KEY_DISCARDED").processing(id));
    }

    @Override
    public CipherResult encrypt(CurrentUser user, CipherAlgorithm algorithm, UUID keyId, String plaintext) {
        StoredKey key = key(user, algorithm, keyId);
        CipherResult result = timed(key, algorithm, plaintext, () -> switch (algorithm) {
            case AES_256_GCM -> engine.encryptAes(key.secret(), plaintext);
            case RSA_OAEP_SHA256 -> engine.encryptRsa(key.pair().getPublic(), plaintext);
            case HYBRID_RSA_AES -> engine.encryptHybrid(key.pair().getPublic(), plaintext);
        });
        audit(user, "TEXT_ENCRYPTED", algorithm.name());
        return result;
    }

    @Override
    public CipherResult decrypt(CurrentUser user, CipherAlgorithm algorithm, UUID keyId, String payload) {
        StoredKey key = key(user, algorithm, keyId);
        try {
            CipherResult result = timed(key, algorithm, payload, () -> switch (algorithm) {
                case AES_256_GCM -> engine.decryptAes(key.secret(), payload);
                case RSA_OAEP_SHA256 -> engine.decryptRsa(key.pair().getPrivate(), payload);
                case HYBRID_RSA_AES -> engine.decryptHybrid(key.pair().getPrivate(), payload);
            });
            audit(user, "TEXT_DECRYPTED", algorithm.name());
            return result;
        } catch (DataShieldException e) {
            audit.record(AuditTrail.Entry.success(user, "TEXT_DECRYPTED").outcome(AuditOutcome.FAILURE)
                    .with(Map.of("algorithm", algorithm.name(), "reason", e.code())));
            throw e;
        }
    }

    @Override
    public Session open(String ownerId) {
        StoredKey key = vault.store(ownerId, CipherAlgorithm.AES_256_GCM, engine.newAesKey(), null);
        return new Session(key.id(), value -> engine.encryptAes(key.secret(), value));
    }

    @Override
    public HashResult hash(CurrentUser user, Hashing.Algorithm algorithm, String value) {
        HashResult result = timedHash(algorithm.name(), () -> Hashing.hash(algorithm, value));
        audit(user, "HASH_GENERATED", algorithm.name());
        return result;
    }

    @Override
    public HashResult hmac(CurrentUser user, String secret, String value) {
        HashResult result = timedHash("HMAC_SHA256", () -> Hashing.hmacSha256(secret.getBytes(StandardCharsets.UTF_8), value));
        audit(user, "HASH_GENERATED", "HMAC_SHA256");
        return result;
    }

    @Override
    public List<HashResult> legacy(String value) {
        return Arrays.stream(Hashing.Legacy.values()).map(a -> timedHash(a.name(), () -> Hashing.legacy(a, value))).toList();
    }

    @Override
    public Hashing.Avalanche avalanche(Hashing.Algorithm algorithm, String first, String second) {
        return Hashing.avalanche(algorithm, first, second);
    }

    @Override
    public HashResult fileHash(CurrentUser user, Hashing.Algorithm algorithm, InputStream content) {
        HashResult result = timedHash(algorithm.name(), () -> {
            try {
                return Hashing.hash(algorithm, content);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        audit(user, "FILE_INTEGRITY_CHECKED", algorithm.name());
        return result;
    }

    @Override
    public PasswordResult hashPassword(CurrentUser user, PasswordHasher.Scheme scheme, String password) {
        long start = System.nanoTime();
        String first = passwords.hash(scheme, password);
        long elapsed = System.nanoTime() - start;
        audit(user, "PASSWORD_HASH_DEMO", scheme.name());
        return new PasswordResult(scheme, first, passwords.hash(scheme, password), elapsed);
    }

    @Override
    public boolean verifyPassword(CurrentUser user, String password, String hash) {
        boolean valid = passwords.verify(password, hash);
        audit.record(AuditTrail.Entry.success(user, "PASSWORD_VERIFY_DEMO").with(Map.of("match", String.valueOf(valid))));
        return valid;
    }

    @Override
    public List<Benchmark> benchmark(String value) {
        List<Benchmark> results = new ArrayList<>();
        for (Hashing.Algorithm algorithm : Hashing.Algorithm.values()) {
            for (int i = 0; i < WARM_UP; i++) Hashing.hash(algorithm, value);
            results.add(measure(algorithm.name(), FAST_ITERATIONS, () -> Hashing.hash(algorithm, value)));
        }
        for (PasswordHasher.Scheme scheme : PasswordHasher.Scheme.values()) {
            results.add(measure(scheme.name(), SLOW_ITERATIONS, () -> passwords.hash(scheme, value)));
        }
        return results;
    }

    @Override
    public CpfBruteForce.Result bruteForceCpf(CurrentUser user, String cpf) {
        CpfBruteForce.Result result = CpfBruteForce.run(cpf.replaceAll("\\D", ""));
        audit(user, "LOW_ENTROPY_DEMO", "SHA_256");
        return result;
    }

    private StoredKey key(CurrentUser user, CipherAlgorithm algorithm, UUID id) {
        StoredKey key = vault.get(user.id(), id);
        if (key.algorithm().usesKeyPair() != algorithm.usesKeyPair()) {
            throw DataShieldException.invalid("KEY_ALGORITHM_MISMATCH", "The key does not fit the selected algorithm");
        }
        return key;
    }

    private void audit(CurrentUser user, String operation, String algorithm) {
        audit.record(AuditTrail.Entry.success(user, operation).with(Map.of("algorithm", algorithm)));
    }

    private static Benchmark measure(String name, int iterations, Runnable action) {
        long start = System.nanoTime();
        for (int i = 0; i < iterations; i++) action.run();
        return new Benchmark(name, iterations, (System.nanoTime() - start) / 1_000.0 / iterations);
    }

    private static HashResult timedHash(String algorithm, Supplier<String> action) {
        long start = System.nanoTime();
        String hash = action.get();
        return new HashResult(algorithm, hash, hash.length() * 4, System.nanoTime() - start);
    }

    private static CipherResult timed(StoredKey key, CipherAlgorithm algorithm, String input, Supplier<String> action) {
        long start = System.nanoTime();
        String output = action.get();
        long elapsed = System.nanoTime() - start;
        return new CipherResult(algorithm, key.id(), algorithm.keyBits(), output, bytes(input), bytes(output), elapsed);
    }

    private static int bytes(String value) { return value.getBytes(StandardCharsets.UTF_8).length; }

    /** Only the public half ever leaves the vault. */
    private static KeyInfo info(StoredKey key) {
        String pem = key.pair() == null ? null : "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(key.pair().getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----";
        return new KeyInfo(key.id(), key.algorithm(), key.algorithm().keyBits(), pem, key.createdAt(), key.expiresAt());
    }
}
