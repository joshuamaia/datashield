package br.com.joshuamaia.datashield.policy.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.policy.application.ports.in.ManagePolicies;
import br.com.joshuamaia.datashield.policy.domain.*;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import br.com.joshuamaia.datashield.shared.infrastructure.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/policies")
class PolicyController {

    record PolicyRequest(@NotBlank @Size(max = 120) String name, @Size(max = 500) String description, @Min(0) @Max(1000) int priority,
                         @NotNull PolicyDefinition definition, Long lockVersion) { }
    record PolicyResponse(UUID id, String name, String description, int version, int priority, ProtectionPolicy.Status status, PolicyDefinition definition,
                          String owner, Instant createdAt, Instant updatedAt, long lockVersion) { }
    record SimulationRequest(@NotNull DataType dataType, @NotNull ClassificationLevel classification, @Size(max = 80) String fieldName,
                             PolicySubject.Purpose purpose, @Min(0) @Max(100) int confidence) { }
    record SimulationResponse(boolean matches, PolicyResponse winner, List<PolicyResponse> overridden) { }
    record ConflictResponse(PolicyResponse winner, PolicyResponse loser, PolicySubject example, boolean samePriority) { }
    record Exchange(@NotNull @Min(1) @Max(1) Integer formatVersion, @NotEmpty @Size(max = 100) List<@Valid PolicyRequest> policies) { }

    @Mapper
    interface PolicyDtoMapper {
        @Mapping(target = "owner", source = "ownerName") PolicyResponse toResponse(ProtectionPolicy policy);
        ManagePolicies.Draft toDraft(PolicyRequest request);
        @Mapping(target = "lockVersion", ignore = true) PolicyRequest toExchange(ProtectionPolicy policy);
        PolicySubject toSubject(SimulationRequest request);
    }

    private final ManagePolicies policies;
    private final PolicyDtoMapper mapper;

    PolicyController(ManagePolicies policies, PolicyDtoMapper mapper) {
        this.policies = policies;
        this.mapper = mapper;
    }

    @GetMapping
    PageResult<PolicyResponse> list(@RequestParam(required = false) ProtectionPolicy.Status status, Paging paging) {
        return policies.list(status, paging.number(), paging.length()).map(mapper::toResponse);
    }

    @GetMapping("/{id}") PolicyResponse get(@PathVariable UUID id) { return mapper.toResponse(policies.get(id)); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    PolicyResponse create(CurrentUser user, @Valid @RequestBody PolicyRequest request) { return mapper.toResponse(policies.create(user, mapper.toDraft(request))); }

    @PutMapping("/{id}")
    PolicyResponse update(CurrentUser user, @PathVariable UUID id, @Valid @RequestBody PolicyRequest request) {
        if (request.lockVersion() == null) throw DataShieldException.invalid("LOCK_VERSION_REQUIRED", "Send the lockVersion received when the policy was loaded");
        return mapper.toResponse(policies.update(user, id, mapper.toDraft(request), request.lockVersion()));
    }

    @PostMapping("/{id}/activate") PolicyResponse activate(CurrentUser user, @PathVariable UUID id) { return mapper.toResponse(policies.changeStatus(user, id, ProtectionPolicy.Status.ACTIVE)); }

    @PostMapping("/{id}/deactivate") PolicyResponse deactivate(CurrentUser user, @PathVariable UUID id) { return mapper.toResponse(policies.changeStatus(user, id, ProtectionPolicy.Status.INACTIVE)); }

    @PostMapping("/{id}/duplicate") @ResponseStatus(HttpStatus.CREATED)
    PolicyResponse duplicate(CurrentUser user, @PathVariable UUID id) { return mapper.toResponse(policies.duplicate(user, id)); }

    @GetMapping("/{id}/versions") List<PolicyVersion> versions(@PathVariable UUID id) { return policies.history(id); }

    @PostMapping("/{id}/simulate")
    SimulationResponse simulate(CurrentUser user, @PathVariable UUID id, @Valid @RequestBody SimulationRequest request) {
        ManagePolicies.Simulation s = policies.simulate(user, id, mapper.toSubject(request));
        return s.decision() == null ? new SimulationResponse(s.matches(), null, List.of())
                : new SimulationResponse(s.matches(), mapper.toResponse(s.decision().winner()), s.decision().overridden().stream().map(mapper::toResponse).toList());
    }

    @GetMapping("/conflicts")
    List<ConflictResponse> conflicts() {
        return policies.conflicts().stream().map(c -> new ConflictResponse(mapper.toResponse(c.winner()), mapper.toResponse(c.loser()), c.example(), c.samePriority())).toList();
    }

    @GetMapping("/export") Exchange export(CurrentUser user) { return new Exchange(1, policies.export(user).stream().map(mapper::toExchange).toList()); }

    @PostMapping("/import") @ResponseStatus(HttpStatus.CREATED)
    List<PolicyResponse> importAll(CurrentUser user, @Valid @RequestBody Exchange exchange) {
        return policies.importAll(user, exchange.policies().stream().map(mapper::toDraft).toList()).stream().map(mapper::toResponse).toList();
    }
}
