package br.com.joshuamaia.datashield.processing.application.usecases;

import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;
import br.com.joshuamaia.datashield.classification.application.ports.in.ManageClassification;
import br.com.joshuamaia.datashield.cryptography.application.ports.in.DatasetCipher;
import br.com.joshuamaia.datashield.detection.application.ports.in.BuildDetectionEngine;
import br.com.joshuamaia.datashield.policy.application.ports.in.ManagePolicies;
import br.com.joshuamaia.datashield.processing.application.ports.out.*;
import br.com.joshuamaia.datashield.processing.domain.*;
import br.com.joshuamaia.datashield.protection.application.ports.in.ProtectValues;
import br.com.joshuamaia.datashield.risk.application.ports.in.AssessRisk;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongConsumer;

/** Runs one job from beginning to end on a worker thread, reporting progress from the units really processed. */
@Component
class JobExecution {

    private static final Logger log = LoggerFactory.getLogger(JobExecution.class);

    /** Internal signal, never seen by clients. */
    private static final class Cancelled extends RuntimeException {
        Cancelled() { super(null, null, false, false); }
    }

    private final BuildDetectionEngine engines;
    private final ManageClassification classification;
    private final ManagePolicies policies;
    private final ProtectValues protection;
    private final DatasetCipher ciphers;
    private final AssessRisk risk;
    private final JobRepository jobs;
    private final AnalysisRepository analyses;
    private final TemporaryStorage storage;
    private final ContentInspector inspector;
    private final PreviewStore previews;
    private final JobEvents events;
    private final ProcessingMetrics metrics;
    private final AuditTrail audit;
    private final ProcessingLimits limits;
    private final Clock clock;
    private final Map<FileFormat, DocumentFormat> formats = new EnumMap<>(FileFormat.class);
    private final Map<UUID, AtomicBoolean> cancellations = new ConcurrentHashMap<>();

    JobExecution(BuildDetectionEngine engines, ManageClassification classification, ManagePolicies policies, ProtectValues protection,
                 DatasetCipher ciphers, AssessRisk risk, JobRepository jobs, AnalysisRepository analyses, TemporaryStorage storage,
                 ContentInspector inspector, PreviewStore previews, JobEvents events, ProcessingMetrics metrics, AuditTrail audit,
                 ProcessingLimits limits, Clock clock, List<DocumentFormat> formats) {
        this.engines = engines;
        this.classification = classification;
        this.policies = policies;
        this.protection = protection;
        this.ciphers = ciphers;
        this.risk = risk;
        this.jobs = jobs;
        this.analyses = analyses;
        this.storage = storage;
        this.inspector = inspector;
        this.previews = previews;
        this.events = events;
        this.metrics = metrics;
        this.audit = audit;
        this.limits = limits;
        this.clock = clock;
        formats.forEach(f -> this.formats.put(f.format(), f));
    }

    void register(UUID jobId) { cancellations.put(jobId, new AtomicBoolean()); }

    /** @return false when the job is no longer running in this instance */
    boolean requestCancellation(UUID jobId) {
        AtomicBoolean flag = cancellations.get(jobId);
        if (flag == null) return false;
        flag.set(true);
        return true;
    }

    void run(CurrentUser user, ProcessingJob received) {
        long start = System.nanoTime();
        Tracker tracker = new Tracker(received, cancellations.computeIfAbsent(received.id(), id -> new AtomicBoolean()), start);
        try {
            metrics.active(1);
            process(user, tracker, start);
        } catch (Cancelled e) {
            stop(user, tracker, JobStatus.CANCELLED, "CANCELLED_BY_USER", start);
        } catch (DataShieldException e) {
            stop(user, tracker, JobStatus.FAILED, e.code(), start);
        } catch (IOException e) {
            stop(user, tracker, JobStatus.FAILED, "MALFORMED_CONTENT", start);
        } catch (RuntimeException | OutOfMemoryError | StackOverflowError e) {
            // Parser messages may quote the content, so only the type is logged.
            log.error("Job {} failed unexpectedly: {}", received.id(), e.getClass().getName());
            stop(user, tracker, JobStatus.FAILED, "PROCESSING_ERROR", start);
        } finally {
            metrics.active(-1);
            cancellations.remove(received.id());
            storage.deleteInput(received.ownerId(), received.id());
        }
    }

    private void process(CurrentUser user, Tracker tracker, long start) throws IOException {
        ProcessingJob job = tracker.job;
        DocumentFormat format = formats.get(job.format());
        Path input = storage.input(job.ownerId(), job.id());

        tracker.stage(JobStatus.VALIDATING, 2);
        inspector.inspect(input, job.format());
        long total;
        try (InputStream in = open(input)) {
            total = ContentPipeline.count(format, in, n -> tracker.checkpoint());
        }

        tracker.stage(JobStatus.SCANNING, 10);
        ContentPipeline pipeline = new ContentPipeline(engines.forOwner(job.ownerId()), engines.nativeEngine());
        try (InputStream in = open(input)) {
            pipeline.scan(format, in, tracker.between(10, 50, total));
        }

        tracker.stage(JobStatus.CLASSIFYING, 50);
        var overall = pipeline.classify(classification.matrix());

        tracker.stage(JobStatus.PROTECTING, 55);
        LazyCipher encryptor = new LazyCipher(ciphers, job.ownerId());
        var context = protection.newContext(job.ownerId(), job.id().toString(), encryptor);
        try (InputStream in = open(input); OutputStream out = new BufferedOutputStream(Files.newOutputStream(storage.output(job.ownerId(), job.id())))) {
            pipeline.protect(format, in, out, policies.activeEngine(), job.settings().purpose(), job.settings().protectUnmatched(), protection, context,
                    tracker.between(55, 90, total));
        }

        tracker.stage(JobStatus.GENERATING_OUTPUT, 90);
        previews.write(storage.preview(job.ownerId(), job.id()), pipeline.preview());
        var assessment = risk.evaluate(pipeline.exposedData(), pipeline.records(), job.settings().exposure());
        UUID analysisId = UUID.randomUUID();
        Instant now = clock.instant();
        long millis = elapsed(start);
        Analysis analysis = AnalysisFactory.create(analysisId, job.ownerId(), Analysis.Source.FILE, job.fileLabel(), job.format(), pipeline, overall,
                assessment, job.correlationId(), millis, now);
        tracker.checkpoint();
        analyses.save(analysis, pipeline.items().stream().limit(TextAnalysisService.MAX_LISTED).map(i -> pipeline.toFinding(analysisId, i)).toList());
        ProcessingJob completed = tracker.job.complete(analysisId, encryptor.keyId(), pipeline.policies(), now, now.plus(limits.retention()));
        jobs.save(completed);
        metrics.finished(job.format(), JobStatus.COMPLETED, millis, pipeline.items().size());
        audit.record(AuditTrail.Entry.success(user, "FILE_PROTECTED").processing(job.id()).correlation(job.correlationId())
                .policies(completed.policies()).measured(pipeline.items().size(), millis)
                .with(Map.of("format", job.format().name(), "protected", String.valueOf(pipeline.protectedCount()))));
        events.publish(completed);
    }

    private void stop(CurrentUser user, Tracker tracker, JobStatus status, String code, long start) {
        ProcessingJob job = tracker.job;
        storage.deleteAll(job.ownerId(), job.id());
        ProcessingJob stopped = job.stop(status, code, clock.instant());
        jobs.save(stopped);
        metrics.finished(job.format(), status, elapsed(start), 0);
        audit.record(AuditTrail.Entry.success(user, "FILE_PROTECTED").processing(job.id()).correlation(job.correlationId())
                .outcome(status == JobStatus.CANCELLED ? AuditOutcome.CANCELLED : AuditOutcome.FAILURE)
                .measured(0, elapsed(start)).with(Map.of("format", job.format().name(), "reason", code)));
        events.publish(stopped);
    }

    private static InputStream open(Path file) throws IOException { return new BufferedInputStream(Files.newInputStream(file)); }

    private static long elapsed(long start) { return (System.nanoTime() - start) / 1_000_000; }

    /** Current state of the job on its worker thread. */
    private final class Tracker {
        private ProcessingJob job;
        private final AtomicBoolean cancelled;
        private final long deadline;

        Tracker(ProcessingJob job, AtomicBoolean cancelled, long start) {
            this.job = job;
            this.cancelled = cancelled;
            this.deadline = start + limits.maxDuration().toNanos();
        }

        void checkpoint() {
            if (cancelled.get()) throw new Cancelled();
            if (System.nanoTime() > deadline) {
                throw new DataShieldException(DataShieldException.Kind.LIMIT, "PROCESSING_TIMEOUT", "Processing exceeded the time limit");
            }
        }

        void stage(JobStatus status, int percent) {
            checkpoint();
            job = job.moveTo(status, percent);
            jobs.save(job);
            events.publish(job);
        }

        /** Maps processed units to a slice of the bar and publishes only when the percentage changes. */
        LongConsumer between(int from, int to, long total) {
            return done -> {
                checkpoint();
                int percent = (int) (from + (to - from) * Math.min(1.0, (double) done / Math.max(1, total)));
                if (percent > job.progress() || done == total) {
                    job = job.advance(percent, done, total);
                    events.publish(job);
                }
            };
        }
    }
}
