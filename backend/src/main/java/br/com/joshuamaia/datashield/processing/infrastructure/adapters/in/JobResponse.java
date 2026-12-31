package br.com.joshuamaia.datashield.processing.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.processing.domain.JobStatus;
import br.com.joshuamaia.datashield.risk.domain.Exposure;

import java.time.Instant;
import java.util.UUID;

record JobResponse(UUID id, String fileLabel, FileFormat format, long sizeBytes, Purpose purpose, Exposure exposure, JobStatus status, int progress,
                   long processedUnits, long totalUnits, String errorCode, UUID analysisId, UUID encryptionKeyId, String policies, boolean downloadable,
                   Instant createdAt, Instant finishedAt, Instant expiresAt) { }
