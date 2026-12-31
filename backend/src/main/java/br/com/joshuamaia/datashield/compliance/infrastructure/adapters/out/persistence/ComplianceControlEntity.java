package br.com.joshuamaia.datashield.compliance.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.compliance.domain.ComplianceControl;

import java.time.Instant;

@Entity @Table(name = "compliance_control") @Getter @Setter
class ComplianceControlEntity {
    @Id private String code;
    @Enumerated(EnumType.STRING) private ComplianceControl.Principle principle;
    private String titlePt;
    private String titleEn;
    private String descriptionPt;
    private String descriptionEn;
    private String recommendationPt;
    private String recommendationEn;
    @Column(name = "legal_references") private String references;
    private String feature;
    private String checkKey;
    private boolean enabled;
    @Enumerated(EnumType.STRING) private ComplianceControl.Status status;
    private String evidence;
    private String updatedBy;
    private Instant updatedAt;
    @Version private Long version;
}
