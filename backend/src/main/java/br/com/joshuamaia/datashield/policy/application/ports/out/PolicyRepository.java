package br.com.joshuamaia.datashield.policy.application.ports.out;

import br.com.joshuamaia.datashield.policy.domain.PolicyVersion;
import br.com.joshuamaia.datashield.policy.domain.ProtectionPolicy;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PolicyRepository {
    PageResult<ProtectionPolicy> find(ProtectionPolicy.Status status, int page, int size);
    List<ProtectionPolicy> findAll();
    List<ProtectionPolicy> findActive();
    Optional<ProtectionPolicy> findById(UUID id);
    /** Saves the policy and, when {@code changedBy} is present, a snapshot of its content. */
    ProtectionPolicy save(ProtectionPolicy policy, String changedBy);
    List<PolicyVersion> versions(UUID policyId);
}
