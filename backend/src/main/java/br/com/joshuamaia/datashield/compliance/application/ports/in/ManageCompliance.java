package br.com.joshuamaia.datashield.compliance.application.ports.in;

import br.com.joshuamaia.datashield.compliance.domain.*;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.List;
import java.util.UUID;

public interface ManageCompliance {
    List<ComplianceControl> controls();
    ComplianceControl update(CurrentUser user, String code, boolean enabled, ComplianceControl.Status status, String evidence);
    ComplianceAssessment assess(CurrentUser user);
    PageResult<ComplianceAssessment> history(int page, int size);
    ComplianceAssessment get(UUID id);
}
