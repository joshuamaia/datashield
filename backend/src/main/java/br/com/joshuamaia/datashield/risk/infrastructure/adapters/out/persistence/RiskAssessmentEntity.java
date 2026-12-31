package br.com.joshuamaia.datashield.risk.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.risk.domain.Exposure;
import br.com.joshuamaia.datashield.risk.domain.RiskAssessor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "risk_assessment") @Getter @Setter
class RiskAssessmentEntity {
    @Id private UUID id;
    private String ownerId;
    private UUID analysisId;
    @Enumerated(EnumType.STRING) private Exposure exposure;
    private long records;
    @Column(columnDefinition = "smallint") private Short initialScore;
    @Column(columnDefinition = "smallint") private Short residualScore;
    private String modelVersion;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "details") private RiskAssessor.Assessment assessment;
    private Instant createdAt;
}
