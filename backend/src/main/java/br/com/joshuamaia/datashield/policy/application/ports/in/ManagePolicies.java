package br.com.joshuamaia.datashield.policy.application.ports.in;

import br.com.joshuamaia.datashield.policy.domain.*;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.List;
import java.util.UUID;

public interface ManagePolicies {
    record Draft(String name, String description, int priority, PolicyDefinition definition) { }
    record Simulation(boolean matches, PolicyEngine.Decision decision) { }

    PageResult<ProtectionPolicy> list(ProtectionPolicy.Status status, int page, int size);
    ProtectionPolicy get(UUID id);
    ProtectionPolicy create(CurrentUser user, Draft draft);
    ProtectionPolicy update(CurrentUser user, UUID id, Draft draft, long expectedVersion);
    ProtectionPolicy changeStatus(CurrentUser user, UUID id, ProtectionPolicy.Status status);
    ProtectionPolicy duplicate(CurrentUser user, UUID id);
    List<PolicyVersion> history(UUID id);
    /** Evaluates one policy on its own and together with the active ones. */
    Simulation simulate(CurrentUser user, UUID id, PolicySubject subject);
    List<PolicyEngine.Conflict> conflicts();
    List<ProtectionPolicy> export(CurrentUser user);
    List<ProtectionPolicy> importAll(CurrentUser user, List<Draft> drafts);
    /** Engine with the active policies, for other modules. */
    PolicyEngine activeEngine();
}
