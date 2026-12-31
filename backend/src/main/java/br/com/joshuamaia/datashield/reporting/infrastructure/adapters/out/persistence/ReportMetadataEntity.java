package br.com.joshuamaia.datashield.reporting.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity @Table(name = "report_metadata") @Getter @Setter
class ReportMetadataEntity {
    @Id private UUID id;
    private String ownerId;
    @Enumerated(EnumType.STRING) private ReportMetadata.Type type;
    @Enumerated(EnumType.STRING) private ReportMetadata.Format format;
    private boolean english;
    private String title;
    @JdbcTypeCode(SqlTypes.JSON) private Map<String, String> parameters;
    private Instant createdAt;
}
