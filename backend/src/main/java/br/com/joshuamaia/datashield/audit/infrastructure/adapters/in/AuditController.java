package br.com.joshuamaia.datashield.audit.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.audit.application.ports.in.ConsultAudit;
import br.com.joshuamaia.datashield.audit.domain.AuditEvent;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.PageResult;
import br.com.joshuamaia.datashield.shared.infrastructure.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/audit")
class AuditController {

    enum SessionEvent { LOGIN, LOGOUT }
    record SessionRequest(@NotNull SessionEvent event) { }

    private final ConsultAudit audit;
    private final AuditTrail trail;

    AuditController(ConsultAudit audit, AuditTrail trail) {
        this.audit = audit;
        this.trail = trail;
    }

    @GetMapping PageResult<AuditEvent> search(ConsultAudit.Filter filter, Paging paging) { return audit.search(filter, paging.number(), paging.length()); }

    @GetMapping("/verification") ConsultAudit.Verification verify() { return audit.verify(); }

    /** Called by the BFF, which owns the session, on behalf of the authenticated user. */
    @PostMapping("/sessions") @ResponseStatus(HttpStatus.NO_CONTENT)
    void session(CurrentUser user, @Valid @RequestBody SessionRequest request) { trail.record(AuditTrail.Entry.success(user, "SESSION_" + request.event().name())); }
}
