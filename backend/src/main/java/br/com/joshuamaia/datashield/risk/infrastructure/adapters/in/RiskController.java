package br.com.joshuamaia.datashield.risk.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.risk.application.ports.in.AssessRisk;
import br.com.joshuamaia.datashield.risk.domain.*;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import br.com.joshuamaia.datashield.shared.infrastructure.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/risks")
class RiskController {

    record DataRequest(@NotNull DataType type, @NotNull ClassificationLevel level, @Min(1) @Max(100_000_000) int occurrences, ProtectionTechnique technique) { }
    record AssessRequest(@NotEmpty @Size(max = 100) List<@Valid DataRequest> data, @Min(0) long records, @NotNull Exposure exposure) { }
    record AssessResponse(UUID id, Exposure exposure, long records, RiskAssessor.Assessment assessment, LocalizedText notice, Instant createdAt) {
        static AssessResponse of(StoredRiskAssessment s) {
            return new AssessResponse(s.id(), s.exposure(), s.records(), s.assessment(), NOTICE, s.createdAt());
        }
    }

    private static final LocalizedText NOTICE = LocalizedText.of("O índice é um modelo heurístico educacional, não uma certificação de segurança.",
            "The index is an educational heuristic model, not a security certification.");

    private final AssessRisk risk;

    RiskController(AssessRisk risk) { this.risk = risk; }

    @GetMapping("/model") RiskModel model() { return risk.model(); }

    @GetMapping PageResult<AssessResponse> history(CurrentUser user, Paging paging) { return risk.history(user, paging.number(), paging.length()).map(AssessResponse::of); }

    @PostMapping("/assess") @ResponseStatus(HttpStatus.CREATED)
    AssessResponse assess(CurrentUser user, @Valid @RequestBody AssessRequest r) {
        List<ExposedData> data = r.data().stream().map(d -> new ExposedData(d.type(), d.level(), d.occurrences(), d.technique())).toList();
        return AssessResponse.of(risk.assess(user, null, data, r.records(), r.exposure()));
    }
}
