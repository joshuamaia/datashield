package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface ProcessingJobJpa extends JpaRepository<ProcessingJobEntity, UUID> {
    Optional<ProcessingJobEntity> findByIdAndOwnerId(UUID id, String ownerId);
    Page<ProcessingJobEntity> findByOwnerIdOrderByCreatedAtDesc(String ownerId, Pageable page);
    long countByOwnerIdAndStatusNotIn(String ownerId, Collection<br.com.joshuamaia.datashield.processing.domain.JobStatus> statuses);
    List<ProcessingJobEntity> findByStatusNotIn(Collection<br.com.joshuamaia.datashield.processing.domain.JobStatus> statuses);
    List<ProcessingJobEntity> findByExpiresAtBetween(Instant from, Instant to);
}
