package br.com.joshuamaia.datashield.reporting.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.audit.application.ports.in.ConsultAudit;
import br.com.joshuamaia.datashield.reporting.application.ports.in.Reports;
import br.com.joshuamaia.datashield.reporting.domain.Dashboard;
import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata;
import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata.*;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import br.com.joshuamaia.datashield.shared.infrastructure.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
class ReportController {

    record ReportRequest(@NotNull Type type, @NotNull Format format, boolean english, UUID analysisId, UUID otherAnalysisId, UUID assessmentId) {
        Map<String, String> parameters() {
            Map<String, String> values = new HashMap<>();
            if (analysisId != null) values.put("analysisId", analysisId.toString());
            if (otherAnalysisId != null) values.put("otherAnalysisId", otherAnalysisId.toString());
            if (assessmentId != null) values.put("assessmentId", assessmentId.toString());
            return values;
        }
    }
    record ReportResponse(UUID id, Type type, Format format, String title, Instant createdAt) {
        static ReportResponse of(ReportMetadata r) { return new ReportResponse(r.id(), r.type(), r.format(), r.title(), r.createdAt()); }
    }

    private final Reports reports;

    ReportController(Reports reports) { this.reports = reports; }

    @GetMapping("/dashboard")
    Dashboard dashboard(CurrentUser user, @RequestParam(defaultValue = "30") int days, @RequestParam(defaultValue = "false") boolean allUsers) { return reports.dashboard(user, days, allUsers); }

    @GetMapping("/reports") PageResult<ReportResponse> list(CurrentUser user, Paging paging) { return reports.list(user, paging.number(), paging.length()).map(ReportResponse::of); }

    @PostMapping("/reports") @ResponseStatus(HttpStatus.CREATED)
    ReportResponse create(CurrentUser user, @Valid @RequestBody ReportRequest r) { return ReportResponse.of(reports.create(user, r.type(), r.format(), r.english(), r.parameters())); }

    @GetMapping("/reports/{id}/download") ResponseEntity<byte[]> download(CurrentUser user, @PathVariable UUID id) { return attachment(reports.download(user, id)); }

    @GetMapping("/audit/export")
    ResponseEntity<byte[]> exportAudit(CurrentUser user, ConsultAudit.Filter filter, @RequestParam("as") Format format, @RequestParam(defaultValue = "false") boolean english) {
        return attachment(reports.exportAudit(user, filter, format, english));
    }

    private static ResponseEntity<byte[]> attachment(Reports.File file) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.format().mediaType())).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.name()).build().toString()).body(file.content());
    }
}
