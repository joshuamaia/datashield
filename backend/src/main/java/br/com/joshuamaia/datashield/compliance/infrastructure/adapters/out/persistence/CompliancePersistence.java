package br.com.joshuamaia.datashield.compliance.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.compliance.application.ports.out.ComplianceRepository;
import br.com.joshuamaia.datashield.compliance.domain.*;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class CompliancePersistence implements ComplianceRepository {

    @Mapper
    interface ComplianceMapper {
        @Mapping(target = "title.pt", source = "titlePt") @Mapping(target = "title.en", source = "titleEn")
        @Mapping(target = "description.pt", source = "descriptionPt") @Mapping(target = "description.en", source = "descriptionEn")
        @Mapping(target = "recommendation.pt", source = "recommendationPt") @Mapping(target = "recommendation.en", source = "recommendationEn")
        ComplianceControl toDomain(ComplianceControlEntity entity);
        ComplianceAssessment toDomain(ComplianceAssessmentEntity entity);
        @Mapping(target = "id", expression = "java(java.util.UUID.randomUUID())")
        ComplianceAssessmentEntity toEntity(ComplianceAssessment assessment);
    }

    private final ComplianceControlJpa controls;
    private final ComplianceAssessmentJpa assessments;
    private final ComplianceMapper mapper;

    CompliancePersistence(ComplianceControlJpa controls, ComplianceAssessmentJpa assessments, ComplianceMapper mapper) {
        this.controls = controls;
        this.assessments = assessments;
        this.mapper = mapper;
    }

    @Override public List<ComplianceControl> controls() { return controls.findAll(Sort.by("code")).stream().map(mapper::toDomain).toList(); }

    /** The wording of a control is reference data; only the declaration changes. */
    @Override
    public ComplianceControl save(ComplianceControl control) {
        ComplianceControlEntity entity = controls.findById(control.code()).orElseThrow();
        entity.setEnabled(control.enabled());
        entity.setStatus(control.status());
        entity.setEvidence(control.evidence());
        entity.setUpdatedBy(control.updatedBy());
        entity.setUpdatedAt(control.updatedAt());
        return mapper.toDomain(controls.saveAndFlush(entity));
    }

    @Override public ComplianceAssessment save(ComplianceAssessment assessment) { return mapper.toDomain(assessments.save(mapper.toEntity(assessment))); }

    @Override
    public PageResult<ComplianceAssessment> assessments(int page, int size) {
        Page<ComplianceAssessmentEntity> result = assessments.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size));
        return new PageResult<>(result.map(mapper::toDomain).getContent(), result.getTotalElements(), page, size);
    }

    @Override public Optional<ComplianceAssessment> assessment(UUID id) { return assessments.findById(id).map(mapper::toDomain); }
}
