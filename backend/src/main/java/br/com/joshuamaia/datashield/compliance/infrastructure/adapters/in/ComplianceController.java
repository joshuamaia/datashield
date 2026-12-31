package br.com.joshuamaia.datashield.compliance.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.compliance.application.ports.in.ManageCompliance;
import br.com.joshuamaia.datashield.compliance.domain.*;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import br.com.joshuamaia.datashield.shared.infrastructure.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/compliance")
class ComplianceController {

    record ControlResponse(String code, ComplianceControl.Principle principle, LocalizedText title, LocalizedText description, LocalizedText recommendation, String references,
                           String feature, boolean automatic, boolean enabled, ComplianceControl.Status status, String evidence, String updatedBy, Instant updatedAt) { }
    record ControlRequest(boolean enabled, ComplianceControl.Status status, @Size(max = 2_000) String evidence) { }
    record AssessmentResponse(UUID id, int score, List<ComplianceAssessment.Result> results, int gaps, Instant createdAt) {
        static AssessmentResponse of(ComplianceAssessment a) { return new AssessmentResponse(a.id(), a.score(), a.results(), a.gaps().size(), a.createdAt()); }
    }

    @Mapper
    interface ControlMapper {
        @Mapping(target = "automatic", expression = "java(control.automatic())") ControlResponse toResponse(ComplianceControl control);
    }

    private final ManageCompliance compliance;
    private final ControlMapper mapper;

    ComplianceController(ManageCompliance compliance, ControlMapper mapper) {
        this.compliance = compliance;
        this.mapper = mapper;
    }

    @GetMapping("/controls") List<ControlResponse> controls() { return compliance.controls().stream().map(mapper::toResponse).toList(); }

    @PutMapping("/controls/{code}")
    ControlResponse update(CurrentUser user, @PathVariable String code, @Valid @RequestBody ControlRequest r) {
        return mapper.toResponse(compliance.update(user, code, r.enabled(), r.status(), r.evidence()));
    }

    @PostMapping("/assessments") @ResponseStatus(HttpStatus.CREATED)
    AssessmentResponse assess(CurrentUser user) { return AssessmentResponse.of(compliance.assess(user)); }

    @GetMapping("/assessments") PageResult<AssessmentResponse> history(Paging paging) { return compliance.history(paging.number(), paging.length()).map(AssessmentResponse::of); }

    @GetMapping("/assessments/{id}") AssessmentResponse get(@PathVariable UUID id) { return AssessmentResponse.of(compliance.get(id)); }
}
