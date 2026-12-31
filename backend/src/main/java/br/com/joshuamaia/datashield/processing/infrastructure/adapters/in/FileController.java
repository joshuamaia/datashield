package br.com.joshuamaia.datashield.processing.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.processing.application.ports.in.ProcessFiles;
import br.com.joshuamaia.datashield.processing.application.ports.in.ProcessFiles.*;
import br.com.joshuamaia.datashield.processing.domain.ProcessingJob;
import br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.JobEventHub;
import br.com.joshuamaia.datashield.risk.domain.Exposure;
import br.com.joshuamaia.datashield.shared.application.CorrelationContext;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import br.com.joshuamaia.datashield.shared.infrastructure.web.Paging;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

@RestController
@RequestMapping("/api/v1")
class FileController {

    private static final long STREAM_TIMEOUT_MS = 6 * 60_000;

    private final ProcessFiles files;
    private final JobEventHub hub;
    private final CorrelationContext correlation;
    private final ProcessingDtoMapper mapper;

    FileController(ProcessFiles files, JobEventHub hub, CorrelationContext correlation, ProcessingDtoMapper mapper) {
        this.files = files;
        this.hub = hub;
        this.correlation = correlation;
        this.mapper = mapper;
    }

    @PostMapping(value = "/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE) @ResponseStatus(HttpStatus.ACCEPTED)
    JobResponse upload(CurrentUser user, @RequestPart MultipartFile file, @RequestParam(defaultValue = "INTERNAL_OPERATION") Purpose purpose,
                       @RequestParam(defaultValue = "INTERNAL") Exposure exposure, @RequestParam(defaultValue = "true") boolean protectUnmatched) throws IOException {
        try (InputStream content = file.getInputStream()) {
            return mapper.toResponse(files.submit(user, file.getOriginalFilename(), content, new ProcessingJob.Settings(purpose, exposure, protectUnmatched), correlation.current()));
        }
    }

    @GetMapping("/jobs")
    PageResult<JobResponse> list(CurrentUser user, Paging paging) { return files.list(user, paging.number(), paging.length()).map(job -> mapper.toResponse(hub.latest(job))); }

    @GetMapping("/jobs/{id}") JobResponse get(CurrentUser user, @PathVariable UUID id) { return mapper.toResponse(hub.latest(files.get(user, id))); }

    @GetMapping(value = "/jobs/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter events(CurrentUser user, @PathVariable UUID id) {
        files.get(user, id); // ownership is checked before anything is subscribed
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        AtomicBoolean closed = new AtomicBoolean();
        Runnable unsubscribe = hub.subscribe(id, job -> send(emitter, job, closed));
        emitter.onCompletion(() -> { closed.set(true); unsubscribe.run(); });
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> { closed.set(true); unsubscribe.run(); });
        // Read after subscribing, so a job that finishes in between is not missed.
        send(emitter, hub.latest(files.get(user, id)), closed);
        return emitter;
    }

    private void send(SseEmitter emitter, ProcessingJob job, AtomicBoolean closed) {
        synchronized (emitter) {
            if (closed.get()) return;
            try {
                emitter.send(SseEmitter.event().name("progress").data(mapper.toResponse(job), MediaType.APPLICATION_JSON));
                if (job.status().terminal()) {
                    closed.set(true);
                    emitter.complete();
                }
            } catch (IOException | IllegalStateException e) {
                closed.set(true); // the client left; processing goes on
            }
        }
    }

    @PostMapping("/jobs/{id}/cancel") @ResponseStatus(HttpStatus.ACCEPTED)
    JobResponse cancel(CurrentUser user, @PathVariable UUID id) { return mapper.toResponse(files.cancel(user, id)); }

    @GetMapping("/jobs/{id}/preview") List<PreviewRow> preview(CurrentUser user, @PathVariable UUID id) { return files.preview(user, id); }

    @GetMapping("/jobs/{id}/download")
    ResponseEntity<Resource> download(CurrentUser user, @PathVariable UUID id) {
        Download download = files.download(user, id);
        String name = "protected-" + id.toString().substring(0, 8) + "." + download.job().format().extension();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(download.job().format().mediaType())).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(new FileSystemResource(download.file()));
    }

    @DeleteMapping("/jobs/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(CurrentUser user, @PathVariable UUID id) { files.delete(user, id); }
}
