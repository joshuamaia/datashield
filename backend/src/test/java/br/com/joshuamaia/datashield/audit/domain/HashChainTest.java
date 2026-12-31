package br.com.joshuamaia.datashield.audit.domain;

import br.com.joshuamaia.datashield.audit.domain.HashChain.Problem;
import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class HashChainTest {

    private final HashChain chain = new HashChain("test-audit-key".getBytes());

    private AuditEvent event(long seq, String user, String previous) {
        return chain.seal(new AuditEvent(seq, new UUID(0, seq), Instant.EPOCH, "id", user, "OP", AuditOutcome.SUCCESS, null, null, null, 1, 2L, Map.of("b", "1", "a", "2"), previous, null));
    }

    @Test void validChain() {
        AuditEvent first = event(1, "ana", HashChain.GENESIS);
        assertThat(chain.check(null, first)).isEqualTo(Problem.NONE);
        assertThat(chain.check(first, event(2, "ana", first.hash()))).isEqualTo(Problem.NONE);
    }

    @Test void detectsChangeRemovalAndRelinking() {
        AuditEvent first = event(1, "ana", HashChain.GENESIS);
        AuditEvent second = event(2, "ana", first.hash());
        AuditEvent edited = new AuditEvent(2, second.id(), second.occurredAt(), "id", "bia", "OP", AuditOutcome.SUCCESS, null, null, null, 1, 2L, second.metadata(), first.hash(), second.hash());
        assertThat(chain.check(first, edited)).isEqualTo(Problem.CONTENT_CHANGED);
        assertThat(chain.check(null, second)).isEqualTo(Problem.SEQUENCE_GAP);
        assertThat(chain.check(event(1, "outro", HashChain.GENESIS), second)).isEqualTo(Problem.BROKEN_LINK);
    }

    @Test void anotherKeyCannotForgeTheChain() {
        assertThat(new HashChain("other".getBytes()).check(null, event(1, "ana", HashChain.GENESIS))).isEqualTo(Problem.CONTENT_CHANGED);
    }

    @Test void metadataOrderDoesNotMatter() {
        AuditEvent a = event(1, "ana", HashChain.GENESIS);
        AuditEvent reordered = new AuditEvent(1, a.id(), a.occurredAt(), "id", "ana", "OP", AuditOutcome.SUCCESS, null, null, null, 1, 2L, new TreeMap<>(a.metadata()).descendingMap(), HashChain.GENESIS, a.hash());
        assertThat(chain.check(null, reordered)).isEqualTo(Problem.NONE);
    }
}
