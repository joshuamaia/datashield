package br.com.joshuamaia.datashield.classification.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.classification.application.ports.in.ManageClassification;
import br.com.joshuamaia.datashield.classification.domain.ClassificationMatrix;
import br.com.joshuamaia.datashield.classification.domain.ClassificationRule;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/classifications")
class ClassificationController {

    record MatrixRuleResponse(DataType dataType, DataCategory category, ClassificationLevel level, LocalizedText justification, String updatedBy, Instant updatedAt) {
        static MatrixRuleResponse of(ClassificationRule r) {
            return new MatrixRuleResponse(r.dataType(), r.dataType().category(), r.level(), r.justification(), r.updatedBy(), r.updatedAt());
        }
    }
    record MatrixRuleRequest(@NotNull ClassificationLevel level, @NotBlank @Size(min = 5, max = 500) String justification) { }
    record ClassifyRequest(@NotEmpty @Size(max = 50) List<@NotNull DataType> dataTypes) { }
    record Suggestion(DataType dataType, ClassificationLevel level, LocalizedText justification) { }
    record ClassifyResponse(ClassificationLevel level, LocalizedText justification, List<Suggestion> items) { }

    private final ManageClassification classification;

    ClassificationController(ManageClassification classification) { this.classification = classification; }

    /** Classifies a combination of data types, showing the effect of aggregation. */
    @PostMapping
    ClassifyResponse classify(@Valid @RequestBody ClassifyRequest request) {
        ClassificationMatrix matrix = classification.matrix();
        List<Suggestion> items = request.dataTypes().stream().distinct().map(type -> {
            ClassificationMatrix.Suggestion s = matrix.classify(type, null);
            return new Suggestion(type, s.level(), s.justification());
        }).toList();
        ClassificationLevel highest = items.stream().map(Suggestion::level).reduce(ClassificationLevel.PUBLIC, ClassificationLevel::max);
        ClassificationMatrix.Suggestion overall = matrix.classifySet(request.dataTypes(), highest);
        return new ClassifyResponse(overall.level(), overall.justification(), items);
    }

    @GetMapping("/matrix") List<MatrixRuleResponse> matrix() { return classification.rules().stream().map(MatrixRuleResponse::of).toList(); }

    @PutMapping("/matrix/{type}")
    MatrixRuleResponse update(CurrentUser user, @PathVariable DataType type, @Valid @RequestBody MatrixRuleRequest request) {
        return MatrixRuleResponse.of(classification.updateRule(user, type, request.level(), request.justification()));
    }
}
