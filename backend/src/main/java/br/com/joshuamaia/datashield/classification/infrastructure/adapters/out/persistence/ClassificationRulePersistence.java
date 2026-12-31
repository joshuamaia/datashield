package br.com.joshuamaia.datashield.classification.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.classification.application.ports.out.ClassificationRuleRepository;
import br.com.joshuamaia.datashield.classification.domain.ClassificationRule;
import org.mapstruct.InheritInverseConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
class ClassificationRulePersistence implements ClassificationRuleRepository {

    @Mapper
    interface ClassificationMapper {
        @Mapping(target = "justification.pt", source = "justificationPt") @Mapping(target = "justification.en", source = "justificationEn")
        ClassificationRule toDomain(ClassificationRuleEntity entity);
        @InheritInverseConfiguration @Mapping(target = "dataType", ignore = true) @Mapping(target = "version", ignore = true)
        void update(ClassificationRule rule, @MappingTarget ClassificationRuleEntity entity);
    }

    private final ClassificationRuleJpa jpa;
    private final ClassificationMapper mapper;

    ClassificationRulePersistence(ClassificationRuleJpa jpa, ClassificationMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public List<ClassificationRule> findAll() { return jpa.findAll().stream().map(mapper::toDomain).toList(); }

    @Override
    public ClassificationRule save(ClassificationRule rule) {
        ClassificationRuleEntity entity = jpa.findById(rule.dataType()).orElseThrow();
        mapper.update(rule, entity);
        return mapper.toDomain(jpa.saveAndFlush(entity));
    }
}
