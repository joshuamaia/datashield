package br.com.joshuamaia.datashield.compliance.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.compliance.domain.ComplianceAssessment;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity @Table(name = "compliance_assessment") @Getter @Setter
class ComplianceAssessmentEntity {
    @Id private UUID id;
    private String ownerId;
    @Column(columnDefinition = "smallint") private Short score;
    @JdbcTypeCode(SqlTypes.JSON) private List<ComplianceAssessment.Result> results;
    private Instant createdAt;
}
