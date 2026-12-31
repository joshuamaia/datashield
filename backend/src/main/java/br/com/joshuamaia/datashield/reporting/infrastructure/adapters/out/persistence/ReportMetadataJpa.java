package br.com.joshuamaia.datashield.reporting.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface ReportMetadataJpa extends JpaRepository<ReportMetadataEntity, UUID> {
    Page<ReportMetadataEntity> findByOwnerIdOrderByCreatedAtDesc(String ownerId, Pageable page);
    Optional<ReportMetadataEntity> findByIdAndOwnerId(UUID id, String ownerId);
}
