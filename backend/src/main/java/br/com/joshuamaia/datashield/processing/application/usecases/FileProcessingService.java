package br.com.joshuamaia.datashield.processing.application.usecases;

import br.com.joshuamaia.datashield.detection.application.ports.in.BuildDetectionEngine;
import br.com.joshuamaia.datashield.processing.application.ports.in.ProcessFiles;
import br.com.joshuamaia.datashield.processing.application.ports.out.*;
import br.com.joshuamaia.datashield.processing.domain.*;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

@Service
public class FileProcessingService implements ProcessFiles {

    private static final Logger log = LoggerFactory.getLogger(FileProcessingService.class);

    private final JobRepository jobs;
    private final TemporaryStorage storage;
    private final PreviewStore previews;
    private final JobExecution execution;
    private final JobEvents events;
    private final BuildDetectionEngine engines;
    private final AuditTrail audit;
    private final ProcessingLimits limits;
    private final Clock clock;
    private final ExecutorService workers;

    FileProcessingService(JobRepository jobs, TemporaryStorage storage, PreviewStore previews, JobExecution execution, JobEvents events,
                          BuildDetectionEngine engines, AuditTrail audit, ProcessingLimits limits, Clock clock) {
        this.jobs = jobs;
        this.storage = storage;
        this.previews = previews;
        this.execution = execution;
        this.events = events;
        this.engines = engines;
        this.audit = audit;
        this.limits = limits;
        this.clock = clock;
        // Bounded pool and queue: parsing is CPU and memory bound, so unlimited concurrency would only exhaust the heap.
        this.workers = new ThreadPoolExecutor(limits.workers(), limits.workers(), 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(limits.queueCapacity()), Thread.ofPlatform().name("file-worker-", 0).factory());
    }

    @Override
    public ProcessingJob submit(CurrentUser user, String fileName, InputStream content, ProcessingJob.Settings settings, String correlationId) {
        FileFormat format = FileFormat.fromFileName(fileName);
        if (jobs.countActive(user.id()) >= limits.maxActivePerUser()) {
            throw new DataShieldException(DataShieldException.Kind.LIMIT, "TOO_MANY_JOBS", "Wait for the current files to finish");
        }
        UUID id = UUID.randomUUID();
        try {
            long size = storage.storeInput(user.id(), id, content, limits.maxFileSize().toBytes());
            if (size == 0) throw DataShieldException.invalid("EMPTY_FILE", "The file is empty");
            String label = TextAnalysisService.safeLabel(engines.nativeEngine(), fileName);
            ProcessingJob job = jobs.save(ProcessingJob.received(id, user.id(), label, format, size, settings, correlationId, clock.instant()));
            execution.register(id);
            enqueue(user, job);
            return job;
        } catch (DataShieldException e) {
            storage.deleteAll(user.id(), id);
            throw e;
        } catch (IOException e) {
            storage.deleteAll(user.id(), id);
            throw new IllegalStateException("The upload could not be stored", e);
        }
    }

    private void enqueue(CurrentUser user, ProcessingJob job) {
        try {
            workers.execute(() -> execution.run(user, job));
        } catch (RejectedExecutionException e) {
            jobs.save(job.stop(JobStatus.FAILED, "QUEUE_FULL", clock.instant()));
            throw new DataShieldException(DataShieldException.Kind.LIMIT, "QUEUE_FULL", "The processing queue is full; try again later");
        }
    }

    @Override
    public ProcessingJob get(CurrentUser user, UUID id) {
        return jobs.findByIdAndOwner(id, user.id()).orElseThrow(() -> DataShieldException.notFound("Job"));
    }

    @Override public PageResult<ProcessingJob> list(CurrentUser user, int page, int size) { return jobs.findByOwner(user.id(), page, size); }

    @Override
    public ProcessingJob cancel(CurrentUser user, UUID id) {
        ProcessingJob job = get(user, id);
        if (job.status().terminal() || !execution.requestCancellation(id)) {
            throw DataShieldException.conflict("JOB_ALREADY_FINISHED", "The job has already finished");
        }
        return job;
    }

    @Override
    public Download download(CurrentUser user, UUID id) {
        ProcessingJob job = available(user, id);
        audit.record(AuditTrail.Entry.success(user, "PROTECTED_FILE_DOWNLOADED").processing(id));
        return new Download(job, storage.output(job.ownerId(), id));
    }

    @Override
    public List<PreviewRow> preview(CurrentUser user, UUID id) {
        ProcessingJob job = available(user, id);
        try {
            return previews.read(storage.preview(job.ownerId(), id));
        } catch (IOException e) {
            throw expired();
        }
    }

    @Override
    public void delete(CurrentUser user, UUID id) {
        ProcessingJob job = get(user, id);
        if (!job.status().terminal()) throw DataShieldException.conflict("JOB_STILL_RUNNING", "Cancel the job before deleting it");
        storage.deleteAll(job.ownerId(), id);
        jobs.delete(id);
        audit.record(AuditTrail.Entry.success(user, "JOB_DELETED").processing(id));
    }

    private ProcessingJob available(CurrentUser user, UUID id) {
        ProcessingJob job = get(user, id);
        if (job.status() != JobStatus.COMPLETED) throw DataShieldException.conflict("JOB_NOT_COMPLETED", "The file is not ready");
        Path output = storage.output(job.ownerId(), id);
        if (!job.downloadable(clock.instant()) || !Files.exists(output)) throw expired();
        return job;
    }

    private static DataShieldException expired() {
        return new DataShieldException(DataShieldException.Kind.GONE, "RESULT_EXPIRED", "The protected file has expired and was removed");
    }

    /** Removes the content of expired results; their metadata remains for the history. */
    @Scheduled(fixedDelayString = "${datashield.processing.purge-interval:PT1M}")
    public void purgeExpired() {
        for (ProcessingJob job : jobs.findExpired(clock.instant())) storage.deleteAll(job.ownerId(), job.id());
    }

    /** Work interrupted by a restart cannot be resumed because the originals are not kept. */
    @EventListener(ApplicationReadyEvent.class)
    public void failInterrupted() {
        for (ProcessingJob job : jobs.findUnfinished()) {
            storage.deleteAll(job.ownerId(), job.id());
            ProcessingJob failed = jobs.save(job.stop(JobStatus.FAILED, "INTERRUPTED", clock.instant()));
            events.publish(failed);
            log.warn("Job {} was interrupted by a restart", job.id());
        }
    }

    @PreDestroy
    void shutdown() { workers.shutdownNow(); }
}
