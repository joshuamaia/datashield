package br.com.joshuamaia.datashield.policy.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.policy.domain.PolicyDefinition;
import br.com.joshuamaia.datashield.policy.domain.ProtectionPolicy;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "protection_policy") @Getter @Setter
class ProtectionPolicyEntity {
    @Id private UUID id;
    private String ownerId;
    private String ownerName;
    private String name;
    private String description;
    @Column(name = "content_version") private int version;
    private int priority;
    @Enumerated(EnumType.STRING) private ProtectionPolicy.Status status;
    @JdbcTypeCode(SqlTypes.JSON) private PolicyDefinition definition;
    private Instant createdAt;
    private Instant updatedAt;
    @Version private Long lockVersion;
}
