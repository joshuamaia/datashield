package br.com.joshuamaia.datashield.audit.application.usecases;

import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;
import br.com.joshuamaia.datashield.audit.application.ports.in.ConsultAudit;
import br.com.joshuamaia.datashield.audit.application.ports.out.AuditEventRepository;
import br.com.joshuamaia.datashield.audit.domain.AuditEvent;
import br.com.joshuamaia.datashield.audit.domain.HashChain;
import br.com.joshuamaia.datashield.shared.application.*;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class AuditService implements AuditTrail, ConsultAudit {

    static final int MAX_EXPORT = 10_000;
    private static final int BATCH = 1_000;
    private static final int MAX_METADATA_VALUE = 120;

    private final AuditEventRepository repository;
    private final CorrelationContext correlation;
    private final HashChain chain;
    private final Clock clock;
    private final TransactionTemplate joined;
    private final TransactionTemplate independent;

    public AuditService(AuditEventRepository repository, CorrelationContext correlation, PlatformSecrets secrets, Clock clock,
                        PlatformTransactionManager transactions) {
        this.repository = repository;
        this.correlation = correlation;
        this.chain = new HashChain(secrets.auditKey());
        this.clock = clock;
        this.joined = new TransactionTemplate(transactions);
        this.independent = new TransactionTemplate(transactions);
        this.independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** A success is committed together with the change it describes; a failure survives the rollback of the operation. */
    @Override
    public void record(Entry entry) {
        (entry.outcome() == AuditOutcome.SUCCESS ? joined : independent).executeWithoutResult(status -> append(entry));
    }

    private void append(Entry e) {
        repository.lockChain();
        AuditEvent last = repository.last().orElse(null);
        Map<String, String> metadata = new TreeMap<>();
        e.metadata().forEach((k, v) -> metadata.put(k, v.length() > MAX_METADATA_VALUE ? v.substring(0, MAX_METADATA_VALUE) : v));
        repository.append(chain.seal(new AuditEvent(last == null ? 1 : last.sequence() + 1, UUID.randomUUID(), clock.instant().truncatedTo(ChronoUnit.MICROS),
                e.user().id(), e.user().username(), e.operation(), e.outcome(), e.correlationId() != null ? e.correlationId() : correlation.current(),
                e.processingId(), e.policyVersion(), e.occurrences(), e.durationMs(), metadata, last == null ? HashChain.GENESIS : last.hash(), null)));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<AuditEvent> search(Filter filter, int page, int size) { return repository.search(filter, page, size); }

    @Override
    @Transactional
    public List<AuditEvent> export(CurrentUser user, Filter filter, String format) {
        List<AuditEvent> events = repository.search(filter, 0, MAX_EXPORT).items();
        record(Entry.success(user, "AUDIT_EXPORTED").measured(events.size(), 0).with(Map.of("format", format)));
        return events;
    }

    @Override
    @Transactional(readOnly = true)
    public Verification verify() {
        AuditEvent previous = null;
        long checked = 0;
        for (List<AuditEvent> batch; !(batch = repository.after(previous == null ? 0 : previous.sequence(), BATCH)).isEmpty(); ) {
            for (AuditEvent event : batch) {
                HashChain.Problem problem = chain.check(previous, event);
                if (problem != HashChain.Problem.NONE) return new Verification(false, checked, event.sequence(), problem);
                previous = event;
                checked++;
            }
        }
        return new Verification(true, checked, null, HashChain.Problem.NONE);
    }
}
