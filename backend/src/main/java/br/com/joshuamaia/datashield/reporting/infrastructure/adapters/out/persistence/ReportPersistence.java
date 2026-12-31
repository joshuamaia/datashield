package br.com.joshuamaia.datashield.reporting.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.reporting.application.ports.out.ReportRepository;
import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
class ReportPersistence implements ReportRepository {

    @Mapper
    interface ReportMapper {
        ReportMetadata toDomain(ReportMetadataEntity entity);
        @Mapping(target = "id", expression = "java(java.util.UUID.randomUUID())")
        ReportMetadataEntity toEntity(ReportMetadata report);
    }

    private final ReportMetadataJpa jpa;
    private final ReportMapper mapper;

    ReportPersistence(ReportMetadataJpa jpa, ReportMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public ReportMetadata save(ReportMetadata report) { return mapper.toDomain(jpa.save(mapper.toEntity(report))); }

    @Override
    public PageResult<ReportMetadata> findByOwner(String ownerId, int page, int size) {
        Page<ReportMetadataEntity> result = jpa.findByOwnerIdOrderByCreatedAtDesc(ownerId, PageRequest.of(page, size));
        return new PageResult<>(result.map(mapper::toDomain).getContent(), result.getTotalElements(), page, size);
    }

    @Override public Optional<ReportMetadata> findByIdAndOwner(UUID id, String ownerId) { return jpa.findByIdAndOwnerId(id, ownerId).map(mapper::toDomain); }
}
