package br.com.joshuamaia.datashield.detection.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.detection.application.ports.out.DetectionRuleRepository;
import br.com.joshuamaia.datashield.detection.domain.DetectionRule;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class DetectionRulePersistence implements DetectionRuleRepository {

    @Mapper
    interface RuleMapper {
        DetectionRule toDomain(DetectionRuleEntity entity);
        @Mapping(target = "id", ignore = true) @Mapping(target = "version", ignore = true)
        void update(DetectionRule rule, @MappingTarget DetectionRuleEntity entity);
    }

    private final DetectionRuleJpa jpa;
    private final RuleMapper mapper;

    DetectionRulePersistence(DetectionRuleJpa jpa, RuleMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public List<DetectionRule> findByOwner(String ownerId) { return jpa.findByOwnerIdOrderByCreatedAt(ownerId).stream().map(mapper::toDomain).toList(); }

    @Override public Optional<DetectionRule> findByIdAndOwner(UUID id, String ownerId) { return jpa.findByIdAndOwnerId(id, ownerId).map(mapper::toDomain); }

    @Override
    public DetectionRule save(DetectionRule rule) {
        DetectionRuleEntity entity = rule.id() == null ? new DetectionRuleEntity() : jpa.findById(rule.id()).orElseThrow();
        if (rule.id() == null) entity.setId(UUID.randomUUID());
        mapper.update(rule, entity);
        return mapper.toDomain(jpa.saveAndFlush(entity));
    }

    @Override public void delete(UUID id) { jpa.deleteById(id); }
}
