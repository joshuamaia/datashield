package br.com.joshuamaia.datashield.audit.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity @Immutable @Table(name = "audit_event") @Getter @Setter
class AuditEventEntity {
    @Id @Column(name = "sequence_number") private long sequence;
    private UUID id;
    private Instant occurredAt;
    private String userId;
    private String username;
    private String operation;
    @Enumerated(EnumType.STRING) private AuditOutcome outcome;
    private String correlationId;
    private UUID processingId;
    private String policyVersion;
    private Integer occurrences;
    private Long durationMs;
    @JdbcTypeCode(SqlTypes.JSON) private Map<String, String> metadata;
    @Column(columnDefinition = "bpchar") private String previousHash;
    @Column(columnDefinition = "bpchar") private String hash;
}
