package br.com.joshuamaia.datashield.processing.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.processing.application.ports.in.AnalyzeText;
import br.com.joshuamaia.datashield.processing.application.ports.in.AnalyzeText.*;
import br.com.joshuamaia.datashield.processing.domain.*;
import br.com.joshuamaia.datashield.risk.domain.Exposure;
import br.com.joshuamaia.datashield.risk.domain.RiskAssessor;
import br.com.joshuamaia.datashield.shared.application.CorrelationContext;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import br.com.joshuamaia.datashield.shared.infrastructure.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
class ScanController {

    private static final int MAX_TEXT = 500_000;

    record ScanRequest(@Size(max = 200) String label, @NotBlank @Size(max = MAX_TEXT) String text, FileFormat format, Exposure exposure) { }
    record ProtectRequest(@NotBlank @Size(max = MAX_TEXT) String text, FileFormat format, Purpose purpose, Exposure exposure, Boolean protectUnmatched) { }
    record ReclassifyRequest(@NotNull ClassificationLevel level, @NotBlank @Size(min = 5, max = 500) String reason) { }
    record FindingResponse(UUID id, DataType type, int line, int column, String fieldName, String maskedValue, int confidence, String method, boolean confirmed,
                           String ruleId, ClassificationLevel suggestedLevel, ClassificationLevel level, LocalizedText justification, ProtectionTechnique recommended,
                           ProtectionTechnique applied, String overrideReason, String overriddenBy) {
        static FindingResponse of(Finding f, String masked, LocalizedText justification) {
            return new FindingResponse(f.id(), f.type(), f.line(), f.column(), f.fieldName(), masked, f.confidence(), f.method().name(), f.confirmed(), f.ruleId(),
                    f.suggestedLevel(), f.level(), justification, f.recommended(), f.applied(), f.overrideReason(), f.overriddenBy());
        }
    }
    record ScanResponse(AnalysisResponse analysis, List<FindingResponse> findings, boolean truncated, RiskAssessor.Assessment risk) { }

    private final AnalyzeText analyses;
    private final CorrelationContext correlation;
    private final ProcessingDtoMapper mapper;

    ScanController(AnalyzeText analyses, CorrelationContext correlation, ProcessingDtoMapper mapper) {
        this.analyses = analyses;
        this.correlation = correlation;
        this.mapper = mapper;
    }

    @PostMapping("/scans") @ResponseStatus(HttpStatus.CREATED)
    ScanResponse scan(CurrentUser user, @Valid @RequestBody ScanRequest r) {
        Report report = analyses.scan(user, r.label(), r.text(), r.format() == null ? FileFormat.TXT : r.format(), r.exposure() == null ? Exposure.INTERNAL : r.exposure(), correlation.current());
        return new ScanResponse(mapper.toResponse(report.analysis()), report.findings().stream().map(f -> FindingResponse.of(f.finding(), f.maskedValue(), f.justification())).toList(),
                report.truncated(), report.risk());
    }

    @GetMapping("/scans") PageResult<AnalysisResponse> list(CurrentUser user, Paging paging) { return analyses.list(user, paging.number(), paging.length()).map(mapper::toResponse); }

    @GetMapping("/scans/{id}") AnalysisResponse get(CurrentUser user, @PathVariable UUID id) { return mapper.toResponse(analyses.get(user, id)); }

    /** Values are never stored, so the masked value is only available in the response of the scan itself. */
    @GetMapping("/scans/{id}/findings")
    PageResult<FindingResponse> findings(CurrentUser user, @PathVariable UUID id, Paging paging) {
        return analyses.findings(user, id, paging.number(), paging.length()).map(f -> FindingResponse.of(f, null, null));
    }

    @PatchMapping("/scans/{id}/findings/{findingId}/classification")
    AnalysisResponse reclassify(CurrentUser user, @PathVariable UUID id, @PathVariable UUID findingId, @Valid @RequestBody ReclassifyRequest r) {
        return mapper.toResponse(analyses.reclassify(user, id, findingId, r.level(), r.reason()));
    }

    @DeleteMapping("/scans/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(CurrentUser user, @PathVariable UUID id) { analyses.delete(user, id); }

    @PostMapping("/protection/text")
    ProtectedText protect(CurrentUser user, @Valid @RequestBody ProtectRequest r) {
        return analyses.protect(user, r.text(), r.format() == null ? FileFormat.TXT : r.format(), r.purpose() == null ? Purpose.INTERNAL_OPERATION : r.purpose(),
                r.exposure() == null ? Exposure.INTERNAL : r.exposure(), r.protectUnmatched() == null || r.protectUnmatched());
    }
}
