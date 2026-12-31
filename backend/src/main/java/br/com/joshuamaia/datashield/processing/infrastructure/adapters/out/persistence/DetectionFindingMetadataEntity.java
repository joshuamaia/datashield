package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.detection.domain.DetectionMethod;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "detection_finding_metadata") @Getter @Setter
class DetectionFindingMetadataEntity implements Persistable<UUID> {
    @Id private UUID id;
    private UUID analysisId;
    @Enumerated(EnumType.STRING) @Column(name = "data_type") private DataType type;
    @Column(name = "line_number") private int line;
    @Column(name = "column_number") private int column;
    private String fieldName;
    @Column(columnDefinition = "smallint") private Short confidence;
    @Enumerated(EnumType.STRING) private DetectionMethod method;
    private boolean confirmed;
    private String ruleId;
    @Enumerated(EnumType.STRING) private ClassificationLevel suggestedLevel;
    @Enumerated(EnumType.STRING) private ClassificationLevel level;
    @Enumerated(EnumType.STRING) private ProtectionTechnique recommended;
    @Enumerated(EnumType.STRING) private ProtectionTechnique applied;
    private String overrideReason;
    private String overriddenBy;
    private Instant overriddenAt;
    /** The identifier is assigned by the domain; without this flag every insert would be preceded by a select. */
    @Transient private boolean stored;

    @PostLoad @PostPersist void markStored() { stored = true; }
    @Override public boolean isNew() { return !stored; }
}
