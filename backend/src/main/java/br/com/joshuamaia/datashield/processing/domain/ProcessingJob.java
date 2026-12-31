package br.com.joshuamaia.datashield.processing.domain;

import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.risk.domain.Exposure;

import java.time.Instant;
import java.util.UUID;

/** Asynchronous protection of one file. Holds metadata only; content lives in temporary storage until it expires. */
public record ProcessingJob(UUID id, String ownerId, String fileLabel, FileFormat format, long sizeBytes, Settings settings,
                            JobStatus status, int progress, long processedUnits, long totalUnits, String errorCode,
                            UUID analysisId, UUID encryptionKeyId, String policies, String correlationId,
                            Instant createdAt, Instant finishedAt, Instant expiresAt) {

    /** @param protectUnmatched applies the recommended technique to findings that no policy covers */
    public record Settings(Purpose purpose, Exposure exposure, boolean protectUnmatched) { }

    public static ProcessingJob received(UUID id, String ownerId, String label, FileFormat format, long size, Settings settings,
                                         String correlationId, Instant now) {
        return new ProcessingJob(id, ownerId, label, format, size, settings, JobStatus.RECEIVED, 0, 0, 0, null, null, null, null,
                correlationId, now, null, null);
    }

    public ProcessingJob moveTo(JobStatus next, int percent) {
        if (!status.canMoveTo(next)) throw new IllegalStateException("Invalid transition " + status + " -> " + next);
        return copy(next, percent, processedUnits, totalUnits, errorCode, analysisId, encryptionKeyId, policies, finishedAt, expiresAt);
    }

    public ProcessingJob advance(int percent, long processed, long total) {
        return copy(status, Math.max(progress, percent), processed, total, errorCode, analysisId, encryptionKeyId, policies, finishedAt, expiresAt);
    }

    public ProcessingJob complete(UUID analysis, UUID keyId, String policyReferences, Instant now, Instant expiry) {
        return moveTo(JobStatus.COMPLETED, 100).copy(JobStatus.COMPLETED, 100, processedUnits, totalUnits, null, analysis, keyId, policyReferences, now, expiry);
    }

    public ProcessingJob stop(JobStatus terminal, String code, Instant now) {
        return moveTo(terminal, progress).copy(terminal, progress, processedUnits, totalUnits, code, analysisId, encryptionKeyId, policies, now, null);
    }

    public boolean downloadable(Instant now) { return status == JobStatus.COMPLETED && expiresAt != null && expiresAt.isAfter(now); }

    private ProcessingJob copy(JobStatus s, int p, long done, long total, String error, UUID analysis, UUID key, String refs, Instant finished, Instant expires) {
        return new ProcessingJob(id, ownerId, fileLabel, format, sizeBytes, settings, s, p, done, total, error, analysis, key, refs,
                correlationId, createdAt, finished, expires);
    }
}
