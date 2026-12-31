package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Entity @Table(name = "analysis_summary") @Getter @Setter
class AnalysisSummaryEntity {
    @Id private UUID analysisId;
    @MapsId @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "analysis_id") private AnalysisEntity analysis;
    private int total;
    private int confirmed;
    private int possible;
    private int protectedCount;
    @JdbcTypeCode(SqlTypes.JSON) private Map<DataType, Integer> byType;
    @JdbcTypeCode(SqlTypes.JSON) private Map<ClassificationLevel, Integer> byLevel;
    @JdbcTypeCode(SqlTypes.JSON) private Map<ProtectionTechnique, Integer> techniques;
    @Column(columnDefinition = "smallint") private Short initialRisk;
    @Column(columnDefinition = "smallint") private Short residualRisk;
}
