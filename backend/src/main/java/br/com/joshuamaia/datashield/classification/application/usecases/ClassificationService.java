package br.com.joshuamaia.datashield.classification.application.usecases;

import br.com.joshuamaia.datashield.classification.application.ports.in.ManageClassification;
import br.com.joshuamaia.datashield.classification.application.ports.out.ClassificationRuleRepository;
import br.com.joshuamaia.datashield.classification.domain.ClassificationMatrix;
import br.com.joshuamaia.datashield.classification.domain.ClassificationRule;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class ClassificationService implements ManageClassification {

    private final ClassificationRuleRepository repository;
    private final AuditTrail audit;
    private final Clock clock;

    public ClassificationService(ClassificationRuleRepository repository, AuditTrail audit, Clock clock) {
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ClassificationMatrix matrix() { return new ClassificationMatrix(repository.findAll()); }

    @Override
    @Transactional(readOnly = true)
    public List<ClassificationRule> rules() {
        return repository.findAll().stream().sorted(Comparator.comparing(ClassificationRule::dataType)).toList();
    }

    @Override
    @Transactional
    public ClassificationRule updateRule(CurrentUser user, DataType type, ClassificationLevel level, String justification) {
        ClassificationRule current = repository.findAll().stream().filter(r -> r.dataType() == type).findFirst()
                .orElseThrow(() -> DataShieldException.notFound("Classification rule"));
        ClassificationRule saved = repository.save(new ClassificationRule(type, level, LocalizedText.of(justification, justification),
                user.username(), clock.instant(), current.version()));
        audit.record(AuditTrail.Entry.success(user, "CLASSIFICATION_RULE_UPDATED")
                .with(Map.of("dataType", type.name(), "from", current.level().name(), "to", level.name())));
        return saved;
    }
}
