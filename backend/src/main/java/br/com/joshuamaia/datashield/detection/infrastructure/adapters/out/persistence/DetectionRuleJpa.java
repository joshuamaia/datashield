package br.com.joshuamaia.datashield.detection.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface DetectionRuleJpa extends JpaRepository<DetectionRuleEntity, UUID> {
    List<DetectionRuleEntity> findByOwnerIdOrderByCreatedAt(String ownerId);
    Optional<DetectionRuleEntity> findByIdAndOwnerId(UUID id, String ownerId);
}
