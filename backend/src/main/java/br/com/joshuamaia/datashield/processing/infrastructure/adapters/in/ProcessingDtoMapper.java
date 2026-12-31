package br.com.joshuamaia.datashield.processing.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.processing.domain.Analysis;
import br.com.joshuamaia.datashield.processing.domain.ProcessingJob;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
interface ProcessingDtoMapper {
    AnalysisResponse toResponse(Analysis analysis);

    @Mapping(target = "purpose", source = "settings.purpose") @Mapping(target = "exposure", source = "settings.exposure")
    @Mapping(target = "downloadable", expression = "java(job.downloadable(java.time.Instant.now()))")
    JobResponse toResponse(ProcessingJob job);
}
