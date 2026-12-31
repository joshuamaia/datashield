package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface DetectionFindingMetadataJpa extends JpaRepository<DetectionFindingMetadataEntity, UUID> {
    Page<DetectionFindingMetadataEntity> findByAnalysisIdOrderByLineAscColumnAscIdAsc(UUID analysisId, Pageable page);
    List<DetectionFindingMetadataEntity> findByAnalysisId(UUID analysisId);
}
