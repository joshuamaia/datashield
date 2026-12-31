package br.com.joshuamaia.datashield.policy.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.policy.application.ports.out.PolicyRepository;
import br.com.joshuamaia.datashield.policy.domain.PolicyVersion;
import br.com.joshuamaia.datashield.policy.domain.ProtectionPolicy;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class PolicyPersistence implements PolicyRepository {

    @Mapper
    interface PolicyMapper {
        ProtectionPolicy toDomain(ProtectionPolicyEntity entity);
        PolicyVersion toDomain(ProtectionPolicyVersionEntity entity);
        @Mapping(target = "id", ignore = true) @Mapping(target = "lockVersion", ignore = true)
        void update(ProtectionPolicy policy, @MappingTarget ProtectionPolicyEntity entity);
        @Mapping(target = "id", expression = "java(java.util.UUID.randomUUID())") @Mapping(target = "policyId", source = "policy.id")
        @Mapping(target = "createdAt", source = "policy.updatedAt")
        ProtectionPolicyVersionEntity snapshot(ProtectionPolicyEntity policy, String changedBy);
    }

    private final ProtectionPolicyJpa jpa;
    private final ProtectionPolicyVersionJpa versions;
    private final PolicyMapper mapper;

    PolicyPersistence(ProtectionPolicyJpa jpa, ProtectionPolicyVersionJpa versions, PolicyMapper mapper) {
        this.jpa = jpa;
        this.versions = versions;
        this.mapper = mapper;
    }

    @Override
    public PageResult<ProtectionPolicy> find(ProtectionPolicy.Status status, int page, int size) {
        PageRequest request = PageRequest.of(page, size, Sort.by(Sort.Order.desc("priority"), Sort.Order.asc("createdAt"), Sort.Order.asc("id")));
        Page<ProtectionPolicyEntity> result = status == null ? jpa.findAll(request) : jpa.findByStatus(status, request);
        return new PageResult<>(result.map(mapper::toDomain).getContent(), result.getTotalElements(), page, size);
    }

    @Override public List<ProtectionPolicy> findAll() { return jpa.findAll().stream().map(mapper::toDomain).toList(); }

    @Override public List<ProtectionPolicy> findActive() { return jpa.findByStatus(ProtectionPolicy.Status.ACTIVE).stream().map(mapper::toDomain).toList(); }

    @Override public Optional<ProtectionPolicy> findById(UUID id) { return jpa.findById(id).map(mapper::toDomain); }

    @Override
    public ProtectionPolicy save(ProtectionPolicy policy, String changedBy) {
        ProtectionPolicyEntity entity = policy.id() == null ? new ProtectionPolicyEntity() : jpa.findById(policy.id()).orElseThrow();
        if (policy.id() == null) entity.setId(UUID.randomUUID());
        mapper.update(policy, entity);
        ProtectionPolicyEntity saved = jpa.saveAndFlush(entity);
        if (changedBy != null) versions.save(mapper.snapshot(saved, changedBy));
        return mapper.toDomain(saved);
    }

    @Override public List<PolicyVersion> versions(UUID policyId) { return versions.findByPolicyIdOrderByVersionDesc(policyId).stream().map(mapper::toDomain).toList(); }
}
