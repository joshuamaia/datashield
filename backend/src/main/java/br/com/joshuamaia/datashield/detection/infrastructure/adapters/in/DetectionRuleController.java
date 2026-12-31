package br.com.joshuamaia.datashield.detection.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.detection.application.ports.in.ManageDetectionRules;
import br.com.joshuamaia.datashield.detection.domain.DetectionRule;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.mapstruct.Mapper;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/detection-rules")
class DetectionRuleController {

    record RuleRequest(@NotBlank @Size(max = 120) String name, @Size(max = 500) String description,
                       @NotBlank @Size(max = DetectionRule.MAX_PATTERN_LENGTH) String pattern, @Size(max = 80) String fieldHint,
                       @Min(1) @Max(100) int confidence, @NotNull ClassificationLevel classification, boolean enabled) { }
    record RuleResponse(UUID id, String name, String description, String pattern, String fieldHint, int confidence,
                        ClassificationLevel classification, boolean enabled, Instant createdAt, Instant updatedAt) { }
    record TestRequest(@NotNull @Valid RuleRequest rule, @NotNull @Size(max = 10_000) String sample) { }
    record Match(int start, int end) { }

    @Mapper
    interface RuleDtoMapper {
        RuleResponse toResponse(DetectionRule rule);
        ManageDetectionRules.Command toCommand(RuleRequest request);
    }

    private final ManageDetectionRules rules;
    private final RuleDtoMapper mapper;

    DetectionRuleController(ManageDetectionRules rules, RuleDtoMapper mapper) {
        this.rules = rules;
        this.mapper = mapper;
    }

    @GetMapping List<RuleResponse> list(CurrentUser user) { return rules.list(user).stream().map(mapper::toResponse).toList(); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    RuleResponse create(CurrentUser user, @Valid @RequestBody RuleRequest request) { return mapper.toResponse(rules.create(user, mapper.toCommand(request))); }

    @PutMapping("/{id}")
    RuleResponse update(CurrentUser user, @PathVariable UUID id, @Valid @RequestBody RuleRequest request) { return mapper.toResponse(rules.update(user, id, mapper.toCommand(request))); }

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(CurrentUser user, @PathVariable UUID id) { rules.delete(user, id); }

    @PostMapping("/test")
    List<Match> test(CurrentUser user, @Valid @RequestBody TestRequest request) {
        return rules.test(user, mapper.toCommand(request.rule()), request.sample()).stream().map(d -> new Match(d.start(), d.end())).toList();
    }
}
