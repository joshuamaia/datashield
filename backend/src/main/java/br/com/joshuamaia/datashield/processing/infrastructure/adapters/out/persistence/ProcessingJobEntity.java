package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.policy.domain.PolicySubject;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.processing.domain.JobStatus;
import br.com.joshuamaia.datashield.risk.domain.Exposure;

import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "processing_job") @Getter @Setter
class ProcessingJobEntity {
    @Id private UUID id;
    private String ownerId;
    private String fileLabel;
    @Enumerated(EnumType.STRING) private FileFormat format;
    private long sizeBytes;
    @Enumerated(EnumType.STRING) private PolicySubject.Purpose purpose;
    @Enumerated(EnumType.STRING) private Exposure exposure;
    private boolean protectUnmatched;
    @Enumerated(EnumType.STRING) private JobStatus status;
    @Column(columnDefinition = "smallint") private Short progress;
    private long processedUnits;
    private long totalUnits;
    private String errorCode;
    private UUID analysisId;
    private UUID encryptionKeyId;
    private String policies;
    private String correlationId;
    private Instant createdAt;
    private Instant finishedAt;
    private Instant expiresAt;
}
