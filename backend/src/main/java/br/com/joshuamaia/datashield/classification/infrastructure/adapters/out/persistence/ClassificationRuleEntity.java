package br.com.joshuamaia.datashield.classification.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataType;

import java.time.Instant;

@Entity @Table(name = "classification_rule") @Getter @Setter
class ClassificationRuleEntity {
    @Id @Enumerated(EnumType.STRING) private DataType dataType;
    @Enumerated(EnumType.STRING) private ClassificationLevel level;
    private String justificationPt;
    private String justificationEn;
    private String updatedBy;
    private Instant updatedAt;
    @Version private Long version;
}
