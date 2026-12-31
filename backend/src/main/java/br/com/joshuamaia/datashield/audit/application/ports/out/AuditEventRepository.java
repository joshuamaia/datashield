package br.com.joshuamaia.datashield.audit.application.ports.out;

import br.com.joshuamaia.datashield.audit.application.ports.in.ConsultAudit.Filter;
import br.com.joshuamaia.datashield.audit.domain.AuditEvent;
import br.com.joshuamaia.datashield.shared.domain.PageResult;

import java.util.List;
import java.util.Optional;

/** Append and read: there is deliberately no way to change or remove an event. */
public interface AuditEventRepository {
    /** Serialises writers until the transaction ends. */
    void lockChain();
    Optional<AuditEvent> last();
    void append(AuditEvent event);
    PageResult<AuditEvent> search(Filter filter, int page, int size);
    List<AuditEvent> after(long sequence, int limit);
}
