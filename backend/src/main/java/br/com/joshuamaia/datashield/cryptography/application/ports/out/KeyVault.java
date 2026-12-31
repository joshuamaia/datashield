package br.com.joshuamaia.datashield.cryptography.application.ports.out;

import br.com.joshuamaia.datashield.cryptography.domain.CipherAlgorithm;

import javax.crypto.SecretKey;
import java.security.KeyPair;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Temporary storage of laboratory keys. Keys live in memory only and expire. */
public interface KeyVault {
    /** Exactly one of {@code secret} and {@code pair} is present. */
    record StoredKey(UUID id, String ownerId, CipherAlgorithm algorithm, SecretKey secret, KeyPair pair, Instant createdAt, Instant expiresAt) {
        @Override public String toString() { return "StoredKey[" + id + "]"; }
    }

    StoredKey store(String ownerId, CipherAlgorithm algorithm, SecretKey secret, KeyPair pair);
    StoredKey get(String ownerId, UUID id);
    List<StoredKey> list(String ownerId);
    void discard(String ownerId, UUID id);
}
