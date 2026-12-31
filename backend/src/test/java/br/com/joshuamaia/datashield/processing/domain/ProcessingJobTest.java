package br.com.joshuamaia.datashield.processing.domain;

import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.risk.domain.Exposure;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class ProcessingJobTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private final ProcessingJob job = ProcessingJob.received(UUID.randomUUID(), "u", "f.csv", FileFormat.CSV, 10, new ProcessingJob.Settings(Purpose.SUPPORT, Exposure.INTERNAL, true), "c", NOW);

    @Test void stagesFollowTheOrder() {
        ProcessingJob current = job;
        for (JobStatus next : new JobStatus[]{JobStatus.VALIDATING, JobStatus.SCANNING, JobStatus.CLASSIFYING, JobStatus.PROTECTING, JobStatus.GENERATING_OUTPUT}) current = current.moveTo(next, current.progress() + 10);
        ProcessingJob done = current.complete(UUID.randomUUID(), null, null, NOW, NOW.plusSeconds(60));
        assertThat(done.progress()).isEqualTo(100);
        assertThat(done.downloadable(NOW)).isTrue();
        assertThat(done.downloadable(NOW.plusSeconds(60))).isFalse();
        assertThatThrownBy(() -> done.moveTo(JobStatus.FAILED, 1)).isInstanceOf(IllegalStateException.class);
    }

    @Test void stagesCannotBeSkipped() { assertThatThrownBy(() -> job.moveTo(JobStatus.PROTECTING, 1)).isInstanceOf(IllegalStateException.class); }

    @Test void progressNeverGoesBack() { assertThat(job.advance(40, 4, 10).advance(20, 5, 10).progress()).isEqualTo(40); }

    @Test void cancelledJobHasNoDownload() {
        ProcessingJob cancelled = job.stop(JobStatus.CANCELLED, "CANCELLED_BY_USER", NOW);
        assertThat(cancelled.status().terminal()).isTrue();
        assertThat(cancelled.downloadable(NOW)).isFalse();
    }

    @Test void formatComesFromTheExtension() {
        assertThat(FileFormat.fromFileName("a.b.XLSX")).isEqualTo(FileFormat.XLSX);
        for (String name : new String[]{"a.exe", "csv.", "a.xlsm", null}) assertThatThrownBy(() -> FileFormat.fromFileName(name)).isInstanceOf(DataShieldException.class);
    }
}
