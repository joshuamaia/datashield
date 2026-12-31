package br.com.joshuamaia.datashield.policy.application.usecases;

import br.com.joshuamaia.datashield.policy.application.ports.in.ManagePolicies;
import br.com.joshuamaia.datashield.policy.application.ports.out.PolicyRepository;
import br.com.joshuamaia.datashield.policy.domain.*;
import br.com.joshuamaia.datashield.policy.domain.ProtectionPolicy.Status;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.application.Roles;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
@Transactional
public class PolicyService implements ManagePolicies {

    static final int MAX_POLICIES = 200;

    private final PolicyRepository repository;
    private final AuditTrail audit;
    private final Clock clock;

    public PolicyService(PolicyRepository repository, AuditTrail audit, Clock clock) {
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
    }

    @Override @Transactional(readOnly = true)
    public PageResult<ProtectionPolicy> list(Status status, int page, int size) { return repository.find(status, page, size); }

    @Override @Transactional(readOnly = true)
    public ProtectionPolicy get(UUID id) { return repository.findById(id).orElseThrow(() -> DataShieldException.notFound("Policy")); }

    @Override
    public ProtectionPolicy create(CurrentUser user, Draft draft) {
        requireRoom(1);
        return store(user, "POLICY_CREATED", newPolicy(user, draft));
    }

    @Override
    public ProtectionPolicy update(CurrentUser user, UUID id, Draft draft, long expectedVersion) {
        ProtectionPolicy current = editable(user, id);
        if (current.lockVersion() != expectedVersion) {
            throw DataShieldException.conflict("CONCURRENT_UPDATE", "The policy was changed by someone else; reload it");
        }
        return store(user, "POLICY_UPDATED", current.revise(draft.name(), draft.description(), draft.priority(), draft.definition(), clock.instant()));
    }

    @Override
    public ProtectionPolicy changeStatus(CurrentUser user, UUID id, Status status) {
        ProtectionPolicy saved = repository.save(editable(user, id).withStatus(status, clock.instant()), null);
        record(user, "POLICY_" + status.name(), saved);
        return saved;
    }

    @Override
    public ProtectionPolicy duplicate(CurrentUser user, UUID id) {
        requireRoom(1);
        ProtectionPolicy source = get(id);
        String name = source.name().length() > 110 ? source.name().substring(0, 110) : source.name();
        return store(user, "POLICY_DUPLICATED", newPolicy(user, new Draft(name + " (copy)", source.description(), source.priority(), source.definition())));
    }

    @Override @Transactional(readOnly = true)
    public List<PolicyVersion> history(UUID id) { return repository.versions(get(id).id()); }

    @Override @Transactional(readOnly = true)
    public Simulation simulate(CurrentUser user, UUID id, PolicySubject subject) {
        ProtectionPolicy policy = get(id);
        List<ProtectionPolicy> candidates = new ArrayList<>(repository.findActive());
        candidates.removeIf(p -> p.id().equals(id));
        candidates.add(policy);
        return new Simulation(policy.definition().matches(subject), new PolicyEngine(candidates).decide(subject).orElse(null));
    }

    @Override @Transactional(readOnly = true)
    public List<PolicyEngine.Conflict> conflicts() { return activeEngine().conflicts(); }

    @Override
    public List<ProtectionPolicy> export(CurrentUser user) {
        List<ProtectionPolicy> all = repository.findAll();
        audit.record(AuditTrail.Entry.success(user, "POLICIES_EXPORTED").measured(all.size(), 0));
        return all;
    }

    /** Imported policies always start as drafts, so an import never changes what is being enforced. */
    @Override
    public List<ProtectionPolicy> importAll(CurrentUser user, List<Draft> drafts) {
        requireRoom(drafts.size());
        return drafts.stream().map(draft -> store(user, "POLICY_IMPORTED", newPolicy(user, draft))).toList();
    }

    @Override @Transactional(readOnly = true)
    public PolicyEngine activeEngine() { return new PolicyEngine(repository.findActive()); }

    private void requireRoom(int extra) {
        if (repository.findAll().size() + extra > MAX_POLICIES) throw DataShieldException.conflict("POLICY_LIMIT_REACHED", "The policy limit was reached");
    }

    private ProtectionPolicy newPolicy(CurrentUser user, Draft d) {
        Instant now = clock.instant();
        return new ProtectionPolicy(null, user.id(), user.username(), d.name(), d.description(), 1, d.priority(), Status.DRAFT, d.definition(), now, now, 0);
    }

    private ProtectionPolicy store(CurrentUser user, String operation, ProtectionPolicy policy) {
        ProtectionPolicy saved = repository.save(policy, user.username());
        record(user, operation, saved);
        return saved;
    }

    private void record(CurrentUser user, String operation, ProtectionPolicy policy) {
        audit.record(AuditTrail.Entry.success(user, operation).processing(policy.id()).policies("v" + policy.version()));
    }

    /** Everyone reads policies; only the owner or an administrator changes them. */
    private ProtectionPolicy editable(CurrentUser user, UUID id) {
        ProtectionPolicy policy = get(id);
        if (!policy.ownerId().equals(user.id()) && !user.hasAny(Roles.ADMIN)) {
            throw new DataShieldException(DataShieldException.Kind.FORBIDDEN, "NOT_RESOURCE_OWNER", "Only the owner or an administrator can change this policy");
        }
        return policy;
    }
}
