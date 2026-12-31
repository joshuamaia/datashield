package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.processing.application.ports.out.AnalysisRepository;
import br.com.joshuamaia.datashield.processing.domain.Analysis;
import br.com.joshuamaia.datashield.processing.domain.Finding;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@Transactional
class AnalysisPersistence implements AnalysisRepository {

    private final AnalysisJpa analyses;
    private final DetectionFindingMetadataJpa findings;
    private final ProcessingMapper mapper;

    AnalysisPersistence(AnalysisJpa analyses, DetectionFindingMetadataJpa findings, ProcessingMapper mapper) {
        this.analyses = analyses;
        this.findings = findings;
        this.mapper = mapper;
    }

    @Override
    public Analysis save(Analysis analysis, List<Finding> found) {
        AnalysisEntity entity = new AnalysisEntity();
        AnalysisSummaryEntity summary = new AnalysisSummaryEntity();
        mapper.update(analysis, entity);
        mapper.update(analysis.summary(), summary);
        summary.setAnalysis(entity);
        entity.setSummary(summary);
        analyses.saveAndFlush(entity);
        findings.saveAll(found.stream().map(mapper::toEntity).toList());
        return analysis;
    }

    @Override
    public void update(Analysis analysis, Finding finding) {
        AnalysisEntity entity = analyses.findById(analysis.id()).orElseThrow();
        mapper.update(analysis, entity);
        mapper.update(analysis.summary(), entity.getSummary());
        DetectionFindingMetadataEntity row = findings.findById(finding.id()).orElseThrow();
        row.setLevel(finding.level());
        row.setOverrideReason(finding.overrideReason());
        row.setOverriddenBy(finding.overriddenBy());
        row.setOverriddenAt(finding.overriddenAt());
    }

    @Override public Optional<Analysis> findByIdAndOwner(UUID id, String ownerId) { return analyses.findByIdAndOwnerId(id, ownerId).map(mapper::toDomain); }

    @Override
    public PageResult<Analysis> findByOwner(String ownerId, int page, int size) {
        Page<AnalysisEntity> result = analyses.findByOwnerIdOrderByCreatedAtDesc(ownerId, PageRequest.of(page, size));
        return new PageResult<>(result.map(mapper::toDomain).getContent(), result.getTotalElements(), page, size);
    }

    @Override
    public PageResult<Finding> findings(UUID analysisId, int page, int size) {
        Page<DetectionFindingMetadataEntity> result = findings.findByAnalysisIdOrderByLineAscColumnAscIdAsc(analysisId, PageRequest.of(page, size));
        return new PageResult<>(result.map(mapper::toDomain).getContent(), result.getTotalElements(), page, size);
    }

    @Override public List<Finding> allFindings(UUID analysisId) { return findings.findByAnalysisId(analysisId).stream().map(mapper::toDomain).toList(); }

    @Override public void delete(UUID id) { analyses.deleteById(id); }
}
