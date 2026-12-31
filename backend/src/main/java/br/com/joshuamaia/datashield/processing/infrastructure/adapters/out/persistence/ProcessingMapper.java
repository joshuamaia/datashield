package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.processing.domain.*;
import org.mapstruct.*;

@Mapper
interface ProcessingMapper {

    @Mapping(target = "justification.pt", source = "justificationPt") @Mapping(target = "justification.en", source = "justificationEn")
    Analysis toDomain(AnalysisEntity entity);

    @InheritInverseConfiguration @Mapping(target = "summary", ignore = true)
    void update(Analysis analysis, @MappingTarget AnalysisEntity entity);

    @Mapping(target = "analysisId", ignore = true) @Mapping(target = "analysis", ignore = true)
    void update(Analysis.Summary summary, @MappingTarget AnalysisSummaryEntity entity);

    Finding toDomain(DetectionFindingMetadataEntity entity);

    @Mapping(target = "stored", ignore = true)
    DetectionFindingMetadataEntity toEntity(Finding finding);

    @Mapping(target = "settings.purpose", source = "purpose") @Mapping(target = "settings.exposure", source = "exposure")
    @Mapping(target = "settings.protectUnmatched", source = "protectUnmatched")
    ProcessingJob toDomain(ProcessingJobEntity entity);

    @InheritInverseConfiguration
    ProcessingJobEntity toEntity(ProcessingJob job);
}
