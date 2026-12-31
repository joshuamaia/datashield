package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.processing.application.ports.out.ProcessingMetrics;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.processing.domain.JobStatus;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/** Labels are closed enumerations: no user, file name or identifier ever becomes a label. */
@Component
class MicrometerProcessingMetrics implements ProcessingMetrics {

    private final MeterRegistry registry;
    private final AtomicInteger active;

    MicrometerProcessingMetrics(MeterRegistry registry) {
        this.registry = registry;
        this.active = registry.gauge("datashield.jobs.active", new AtomicInteger());
    }

    @Override public void active(int delta) { active.addAndGet(delta); }

    @Override
    public void finished(FileFormat format, JobStatus status, long millis, int findings) {
        registry.timer("datashield.jobs.duration", "format", format.name(), "status", status.name()).record(Duration.ofMillis(millis));
        registry.counter("datashield.findings", "source", "FILE").increment(findings);
    }
}
