package br.com.joshuamaia.datashield.audit.application.ports.in;

import br.com.joshuamaia.datashield.audit.domain.AuditEvent;
import br.com.joshuamaia.datashield.audit.domain.HashChain;
import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ConsultAudit {
    record Filter(String text, String operation, AuditOutcome outcome, Instant from, Instant to, UUID processingId) { }
    record Verification(boolean valid, long eventsChecked, Long brokenAt, HashChain.Problem problem) { }

    PageResult<AuditEvent> search(Filter filter, int page, int size);
    List<AuditEvent> export(CurrentUser user, Filter filter, String format);
    Verification verify();
}
