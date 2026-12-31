package br.com.joshuamaia.datashield.compliance.application.ports.out;

import br.com.joshuamaia.datashield.compliance.domain.*;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ComplianceRepository {
    List<ComplianceControl> controls();
    ComplianceControl save(ComplianceControl control);
    ComplianceAssessment save(ComplianceAssessment assessment);
    PageResult<ComplianceAssessment> assessments(int page, int size);
    Optional<ComplianceAssessment> assessment(UUID id);
}
