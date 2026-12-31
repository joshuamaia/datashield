package br.com.joshuamaia.datashield.policy.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.policy.domain.PolicyDefinition;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "protection_policy_version") @Getter @Setter
class ProtectionPolicyVersionEntity {
    @Id private UUID id;
    private UUID policyId;
    @Column(name = "version_number") private int version;
    private String name;
    private int priority;
    @JdbcTypeCode(SqlTypes.JSON) private PolicyDefinition definition;
    private String changedBy;
    private Instant createdAt;
}
