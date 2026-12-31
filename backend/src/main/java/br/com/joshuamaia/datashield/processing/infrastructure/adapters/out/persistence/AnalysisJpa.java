package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface AnalysisJpa extends JpaRepository<AnalysisEntity, UUID> {
    Optional<AnalysisEntity> findByIdAndOwnerId(UUID id, String ownerId);
    Page<AnalysisEntity> findByOwnerIdOrderByCreatedAtDesc(String ownerId, Pageable page);
}
