package br.com.joshuamaia.datashield.risk.domain;

import java.time.Instant;
import java.util.UUID;

public record StoredRiskAssessment(UUID id, String ownerId, UUID analysisId, Exposure exposure, long records,
                                   RiskAssessor.Assessment assessment, Instant createdAt) { }
