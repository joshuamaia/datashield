package br.com.joshuamaia.datashield.risk.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface RiskAssessmentJpa extends JpaRepository<RiskAssessmentEntity, UUID> {
    Page<RiskAssessmentEntity> findByOwnerIdOrderByCreatedAtDesc(String ownerId, Pageable page);
}
