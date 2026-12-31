package br.com.joshuamaia.datashield.detection.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;

import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "detection_rule") @Getter @Setter
class DetectionRuleEntity {
    @Id private UUID id;
    private String ownerId;
    private String name;
    private String description;
    private String pattern;
    private String fieldHint;
    @Column(columnDefinition = "smallint") private Short confidence;
    @Enumerated(EnumType.STRING) private ClassificationLevel classification;
    private boolean enabled;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long version;
}
