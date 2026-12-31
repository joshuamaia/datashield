package br.com.joshuamaia.datashield.audit.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.audit.application.ports.in.ConsultAudit.Filter;
import br.com.joshuamaia.datashield.audit.application.ports.out.AuditEventRepository;
import br.com.joshuamaia.datashield.audit.domain.AuditEvent;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import org.mapstruct.Mapper;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Repository
class AuditPersistence implements AuditEventRepository {

    @Mapper
    interface AuditMapper {
        AuditEvent toDomain(AuditEventEntity entity);
        AuditEventEntity toEntity(AuditEvent event);
    }

    /** Arbitrary constant that identifies the chain among the advisory locks of the database. */
    private static final long CHAIN_LOCK = 0x4453_4155_4449L;

    private final EntityManager entities;
    private final AuditMapper mapper;

    AuditPersistence(EntityManager entities, AuditMapper mapper) {
        this.entities = entities;
        this.mapper = mapper;
    }

    @Override
    public void lockChain() {
        entities.createNativeQuery("select cast(pg_advisory_xact_lock(:key) as text)", String.class).setParameter("key", CHAIN_LOCK).getSingleResult();
    }

    @Override
    public Optional<AuditEvent> last() {
        return entities.createQuery("select e from AuditEventEntity e order by e.sequence desc", AuditEventEntity.class).setMaxResults(1)
                .getResultStream().findFirst().map(mapper::toDomain);
    }

    @Override
    public void append(AuditEvent event) {
        entities.persist(mapper.toEntity(event));
        entities.flush();
    }

    @Override
    public PageResult<AuditEvent> search(Filter filter, int page, int size) {
        CriteriaBuilder cb = entities.getCriteriaBuilder();
        CriteriaQuery<AuditEventEntity> query = cb.createQuery(AuditEventEntity.class);
        Root<AuditEventEntity> root = query.from(AuditEventEntity.class);
        query.where(conditions(filter, cb, root)).orderBy(cb.desc(root.get("sequence")));
        CriteriaQuery<Long> count = cb.createQuery(Long.class);
        count.select(cb.count(count.from(AuditEventEntity.class)));
        count.where(conditions(filter, cb, (Root<?>) count.getRoots().iterator().next()));
        List<AuditEvent> items = entities.createQuery(query).setFirstResult(page * size).setMaxResults(size).getResultStream().map(mapper::toDomain).toList();
        return new PageResult<>(items, entities.createQuery(count).getSingleResult(), page, size);
    }

    private static Predicate[] conditions(Filter f, CriteriaBuilder cb, Root<?> root) {
        List<Predicate> all = new ArrayList<>();
        if (f.operation() != null && !f.operation().isBlank()) all.add(cb.equal(root.get("operation"), f.operation()));
        if (f.outcome() != null) all.add(cb.equal(root.get("outcome"), f.outcome()));
        if (f.processingId() != null) all.add(cb.equal(root.get("processingId"), f.processingId()));
        if (f.from() != null) all.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), f.from()));
        if (f.to() != null) all.add(cb.lessThan(root.get("occurredAt"), f.to()));
        if (f.text() != null && !f.text().isBlank()) {
            String like = "%" + f.text().strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            all.add(cb.or(cb.like(cb.lower(root.get("username")), like, '\\'), cb.like(cb.lower(root.get("operation")), like, '\\'),
                    cb.like(cb.lower(root.get("correlationId")), like, '\\')));
        }
        return all.toArray(Predicate[]::new);
    }

    @Override
    public List<AuditEvent> after(long sequence, int limit) {
        List<AuditEventEntity> batch = entities.createQuery("select e from AuditEventEntity e where e.sequence > :sequence order by e.sequence", AuditEventEntity.class)
                .setParameter("sequence", sequence).setMaxResults(limit).getResultList();
        List<AuditEvent> events = batch.stream().map(mapper::toDomain).toList();
        batch.forEach(entities::detach); // the whole chain never stays in memory
        return events;
    }
}
