package br.com.joshuamaia.datashield.audit.domain;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.TreeMap;

/**
 * Links every event to the previous one with HMAC-SHA256. Editing, removing or reordering stored events breaks the
 * chain. It is tamper-evident, not tamper-proof: whoever holds the key can rebuild it, and removing the most recent
 * events leaves a shorter chain that is still valid.
 */
public final class HashChain {

    public static final String GENESIS = "0".repeat(64);

    public enum Problem { NONE, SEQUENCE_GAP, BROKEN_LINK, CONTENT_CHANGED }

    private final SecretKeySpec key;

    public HashChain(byte[] key) { this.key = new SecretKeySpec(key, "HmacSHA256"); }

    public AuditEvent seal(AuditEvent event) { return event.sealed(hash(event)); }

    /** @param previous event right before {@code event}, or null when it is the first one */
    public Problem check(AuditEvent previous, AuditEvent event) {
        long expected = previous == null ? 1 : previous.sequence() + 1;
        if (event.sequence() != expected) return Problem.SEQUENCE_GAP;
        if (!event.previousHash().equals(previous == null ? GENESIS : previous.hash())) return Problem.BROKEN_LINK;
        boolean intact = MessageDigest.isEqual(hash(event).getBytes(StandardCharsets.US_ASCII), event.hash().getBytes(StandardCharsets.US_ASCII));
        return intact ? Problem.NONE : Problem.CONTENT_CHANGED;
    }

    private String hash(AuditEvent e) {
        StringBuilder canonical = new StringBuilder();
        // Length prefixes make the representation unambiguous.
        for (Object part : new Object[]{e.sequence(), e.id(), e.occurredAt().truncatedTo(ChronoUnit.MICROS), e.userId(), e.username(), e.operation(),
                e.outcome(), e.correlationId(), e.processingId(), e.policyVersion(), e.occurrences(), e.durationMs(), new TreeMap<>(e.metadata()), e.previousHash()}) {
            String text = String.valueOf(part);
            canonical.append(text.length()).append(':').append(text).append('|');
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
