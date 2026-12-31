package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.processing.application.ports.out.JobRepository;
import br.com.joshuamaia.datashield.processing.domain.JobStatus;
import br.com.joshuamaia.datashield.processing.domain.ProcessingJob;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Only the worker that owns a job writes to it, so the last state always replaces the previous one. */
@Repository
@Transactional
class JobPersistence implements JobRepository {

    private static final Set<JobStatus> TERMINAL = EnumSet.of(JobStatus.COMPLETED, JobStatus.FAILED, JobStatus.CANCELLED);
    /** Window that lets a purge missed during an outage be retried without revisiting the whole history. */
    private static final Duration PURGE_WINDOW = Duration.ofDays(2);

    private final ProcessingJobJpa jpa;
    private final ProcessingMapper mapper;

    JobPersistence(ProcessingJobJpa jpa, ProcessingMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public ProcessingJob save(ProcessingJob job) { return mapper.toDomain(jpa.save(mapper.toEntity(job))); }

    @Override public Optional<ProcessingJob> findByIdAndOwner(UUID id, String ownerId) { return jpa.findByIdAndOwnerId(id, ownerId).map(mapper::toDomain); }

    @Override
    public PageResult<ProcessingJob> findByOwner(String ownerId, int page, int size) {
        Page<ProcessingJobEntity> result = jpa.findByOwnerIdOrderByCreatedAtDesc(ownerId, PageRequest.of(page, size));
        return new PageResult<>(result.map(mapper::toDomain).getContent(), result.getTotalElements(), page, size);
    }

    @Override public long countActive(String ownerId) { return jpa.countByOwnerIdAndStatusNotIn(ownerId, TERMINAL); }

    @Override public List<ProcessingJob> findUnfinished() { return jpa.findByStatusNotIn(TERMINAL).stream().map(mapper::toDomain).toList(); }

    @Override
    public List<ProcessingJob> findExpired(Instant now) { return jpa.findByExpiresAtBetween(now.minus(PURGE_WINDOW), now).stream().map(mapper::toDomain).toList(); }

    @Override public void delete(UUID id) { jpa.deleteById(id); }
}
