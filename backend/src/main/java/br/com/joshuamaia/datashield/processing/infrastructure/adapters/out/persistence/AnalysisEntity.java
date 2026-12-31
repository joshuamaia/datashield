package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.processing.domain.Analysis;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;

import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "analysis") @Getter @Setter
class AnalysisEntity {
    @Id private UUID id;
    private String ownerId;
    @Enumerated(EnumType.STRING) private Analysis.Source source;
    private String label;
    @Enumerated(EnumType.STRING) private FileFormat format;
    private long records;
    @Enumerated(EnumType.STRING) private ClassificationLevel level;
    private String justificationPt;
    private String justificationEn;
    private String correlationId;
    private long durationMs;
    private Instant createdAt;
    @OneToOne(mappedBy = "analysis", cascade = CascadeType.ALL, optional = false, fetch = FetchType.EAGER)
    private AnalysisSummaryEntity summary;
}
