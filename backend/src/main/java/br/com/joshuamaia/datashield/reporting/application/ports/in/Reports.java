package br.com.joshuamaia.datashield.reporting.application.ports.in;

import br.com.joshuamaia.datashield.audit.application.ports.in.ConsultAudit;
import br.com.joshuamaia.datashield.reporting.domain.Dashboard;
import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.Map;
import java.util.UUID;

public interface Reports {
    record File(String name, ReportMetadata.Format format, byte[] content) { }

    /** Administrators and auditors may ask for the aggregate of all users. */
    Dashboard dashboard(CurrentUser user, int days, boolean allUsers);
    ReportMetadata create(CurrentUser user, ReportMetadata.Type type, ReportMetadata.Format format, boolean english, Map<String, String> parameters);
    PageResult<ReportMetadata> list(CurrentUser user, int page, int size);
    File download(CurrentUser user, UUID id);
    File exportAudit(CurrentUser user, ConsultAudit.Filter filter, ReportMetadata.Format format, boolean english);
}
