package br.com.joshuamaia.datashield.cryptography.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.cryptography.application.ports.out.KeyVault;
import br.com.joshuamaia.datashield.cryptography.domain.CipherAlgorithm;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.security.KeyPair;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
class InMemoryKeyVault implements KeyVault {

    private static final int MAX_KEYS_PER_USER = 20;

    private final Map<UUID, StoredKey> keys = new ConcurrentHashMap<>();
    private final Clock clock;
    private final Duration ttl;

    InMemoryKeyVault(Clock clock, @Value("${datashield.crypto.key-ttl:60m}") Duration ttl) {
        this.clock = clock;
        this.ttl = ttl;
    }

    @Override
    public StoredKey store(String ownerId, CipherAlgorithm algorithm, SecretKey secret, KeyPair pair) {
        List<StoredKey> owned = list(ownerId);
        if (owned.size() >= MAX_KEYS_PER_USER) keys.remove(owned.getLast().id());
        Instant now = clock.instant();
        StoredKey key = new StoredKey(UUID.randomUUID(), ownerId, algorithm, secret, pair, now, now.plus(ttl));
        keys.put(key.id(), key);
        return key;
    }

    @Override
    public StoredKey get(String ownerId, UUID id) {
        StoredKey key = id == null ? null : keys.get(id);
        if (key == null || !key.ownerId().equals(ownerId) || !key.expiresAt().isAfter(clock.instant())) {
            throw new DataShieldException(DataShieldException.Kind.NOT_FOUND, "KEY_NOT_FOUND", "The key does not exist or has expired");
        }
        return key;
    }

    /** Most recent first. */
    @Override
    public List<StoredKey> list(String ownerId) {
        Instant now = clock.instant();
        return keys.values().stream().filter(k -> k.ownerId().equals(ownerId) && k.expiresAt().isAfter(now))
                .sorted(Comparator.comparing(StoredKey::createdAt).reversed()).toList();
    }

    @Override public void discard(String ownerId, UUID id) { keys.remove(get(ownerId, id).id()); }

    @Scheduled(fixedDelayString = "PT1M")
    void purge() {
        Instant now = clock.instant();
        keys.values().removeIf(k -> !k.expiresAt().isAfter(now));
    }
}
