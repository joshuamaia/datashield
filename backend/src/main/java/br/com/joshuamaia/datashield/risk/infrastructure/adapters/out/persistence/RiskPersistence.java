package br.com.joshuamaia.datashield.risk.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.risk.application.ports.out.RiskAssessmentRepository;
import br.com.joshuamaia.datashield.risk.domain.StoredRiskAssessment;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
class RiskPersistence implements RiskAssessmentRepository {

    @Mapper
    interface RiskMapper {
        StoredRiskAssessment toDomain(RiskAssessmentEntity entity);
        @Mapping(target = "id", expression = "java(java.util.UUID.randomUUID())")
        @Mapping(target = "initialScore", source = "assessment.initialScore") @Mapping(target = "residualScore", source = "assessment.residualScore")
        @Mapping(target = "modelVersion", source = "assessment.modelVersion")
        RiskAssessmentEntity toEntity(StoredRiskAssessment assessment);
    }

    private final RiskAssessmentJpa jpa;
    private final RiskMapper mapper;

    RiskPersistence(RiskAssessmentJpa jpa, RiskMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public StoredRiskAssessment save(StoredRiskAssessment assessment) { return mapper.toDomain(jpa.save(mapper.toEntity(assessment))); }

    @Override
    public PageResult<StoredRiskAssessment> findByOwner(String ownerId, int page, int size) {
        Page<RiskAssessmentEntity> result = jpa.findByOwnerIdOrderByCreatedAtDesc(ownerId, PageRequest.of(page, size));
        return new PageResult<>(result.map(mapper::toDomain).getContent(), result.getTotalElements(), page, size);
    }
}
