package br.com.joshuamaia.datashield.detection.application.usecases;

import br.com.joshuamaia.datashield.detection.application.ports.in.BuildDetectionEngine;
import br.com.joshuamaia.datashield.detection.application.ports.in.ManageDetectionRules;
import br.com.joshuamaia.datashield.detection.application.ports.out.DetectionRuleRepository;
import br.com.joshuamaia.datashield.detection.application.ports.out.RuleCompiler;
import br.com.joshuamaia.datashield.detection.domain.*;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class DetectionService implements ManageDetectionRules, BuildDetectionEngine {

    static final int MAX_RULES_PER_USER = 50;

    private final DetectionEngine nativeEngine = new DetectionEngine(BuiltInDetectors.all());
    private final DetectionRuleRepository rules;
    private final RuleCompiler compiler;
    private final AuditTrail audit;
    private final Clock clock;

    public DetectionService(DetectionRuleRepository rules, RuleCompiler compiler, AuditTrail audit, Clock clock) {
        this.rules = rules;
        this.compiler = compiler;
        this.audit = audit;
        this.clock = clock;
    }

    @Override public DetectionEngine nativeEngine() { return nativeEngine; }

    @Override
    @Transactional(readOnly = true)
    public DetectionEngine forOwner(String ownerId) {
        List<Detector> custom = rules.findByOwner(ownerId).stream().filter(DetectionRule::enabled).map(compiler::compile).toList();
        return custom.isEmpty() ? nativeEngine : nativeEngine.with(custom);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DetectionRule> list(CurrentUser user) { return rules.findByOwner(user.id()); }

    @Override
    @Transactional
    public DetectionRule create(CurrentUser user, Command command) {
        if (rules.findByOwner(user.id()).size() >= MAX_RULES_PER_USER) {
            throw DataShieldException.conflict("RULE_LIMIT_REACHED", "The limit of custom rules was reached");
        }
        Instant now = clock.instant();
        return store(user, "DETECTION_RULE_CREATED", toRule(null, user.id(), command, now, now, 0));
    }

    @Override
    @Transactional
    public DetectionRule update(CurrentUser user, UUID id, Command command) {
        DetectionRule current = owned(user, id);
        return store(user, "DETECTION_RULE_UPDATED",
                toRule(id, user.id(), command, current.createdAt(), clock.instant(), current.version()));
    }

    @Override
    @Transactional
    public void delete(CurrentUser user, UUID id) {
        rules.delete(owned(user, id).id());
        audit.record(AuditTrail.Entry.success(user, "DETECTION_RULE_DELETED").processing(id));
    }

    @Override
    public List<Detection> test(CurrentUser user, Command command, String sample) {
        Instant now = clock.instant();
        Detector detector = compiler.compile(toRule(UUID.randomUUID(), user.id(), command, now, now, 0));
        return detector.detect(ScanUnit.line(1, sample));
    }

    private DetectionRule store(CurrentUser user, String operation, DetectionRule rule) {
        compiler.compile(rule);
        DetectionRule saved = rules.save(rule);
        audit.record(AuditTrail.Entry.success(user, operation).processing(saved.id()));
        return saved;
    }

    private DetectionRule owned(CurrentUser user, UUID id) {
        return rules.findByIdAndOwner(id, user.id()).orElseThrow(() -> DataShieldException.notFound("Detection rule"));
    }

    private static DetectionRule toRule(UUID id, String owner, Command c, Instant created, Instant updated, long version) {
        return new DetectionRule(id, owner, c.name(), c.description(), c.pattern(), c.fieldHint(), c.confidence(),
                c.classification(), c.enabled(), created, updated, version);
    }
}
