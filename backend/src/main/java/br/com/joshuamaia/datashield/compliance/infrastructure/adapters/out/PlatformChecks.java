package br.com.joshuamaia.datashield.compliance.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.audit.application.ports.in.ConsultAudit;
import br.com.joshuamaia.datashield.classification.application.ports.in.ManageClassification;
import br.com.joshuamaia.datashield.compliance.application.ports.out.AutomaticCheck;
import br.com.joshuamaia.datashield.compliance.domain.ComplianceControl.Status;
import br.com.joshuamaia.datashield.policy.application.ports.in.ManagePolicies;
import br.com.joshuamaia.datashield.policy.domain.ProtectionPolicy;
import br.com.joshuamaia.datashield.processing.application.usecases.ProcessingLimits;
import br.com.joshuamaia.datashield.security.infrastructure.EnvironmentSecrets;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.util.function.Supplier;

/** Evidence texts are neutral facts (numbers and states); the interface translates the control itself. */
@Configuration
class PlatformChecks {

    private record Check(String key, Supplier<AutomaticCheck.Outcome> action) implements AutomaticCheck {
        @Override public Outcome verify() { return action.get(); }
    }

    @Bean AutomaticCheck retentionCheck(ProcessingLimits limits) {
        return new Check("RETENTION_LIMITED", () -> {
            Duration retention = limits.retention();
            return outcome(retention.compareTo(Duration.ofHours(24)) <= 0 ? Status.IMPLEMENTED : Status.PARTIAL, "retention=" + retention);
        });
    }

    @Bean AutomaticCheck policyCheck(ManagePolicies policies) {
        return new Check("ACTIVE_POLICIES", () -> {
            long active = policies.list(ProtectionPolicy.Status.ACTIVE, 0, 1).total();
            return outcome(active > 0 ? Status.IMPLEMENTED : Status.NOT_IMPLEMENTED, "activePolicies=" + active);
        });
    }

    @Bean AutomaticCheck chainCheck(ConsultAudit audit) {
        return new Check("AUDIT_CHAIN_VALID", () -> {
            ConsultAudit.Verification v = audit.verify();
            return outcome(v.valid() ? Status.IMPLEMENTED : Status.NOT_IMPLEMENTED, "eventsChecked=" + v.eventsChecked() + ", valid=" + v.valid());
        });
    }

    @Bean AutomaticCheck appendOnlyCheck(JdbcClient jdbc) {
        return new Check("AUDIT_APPEND_ONLY", () -> {
            boolean canChange = jdbc.sql("select has_table_privilege('audit_event','UPDATE') or has_table_privilege('audit_event','DELETE')")
                    .query(Boolean.class).single();
            return outcome(canChange ? Status.PARTIAL : Status.IMPLEMENTED, "applicationCanChangeEvents=" + canChange);
        });
    }

    @Bean AutomaticCheck matrixCheck(ManageClassification classification) {
        return new Check("CLASSIFICATION_COMPLETE", () -> {
            int rules = classification.rules().size();
            return outcome(rules == DataType.values().length ? Status.IMPLEMENTED : Status.PARTIAL, "classifiedTypes=" + rules + "/" + DataType.values().length);
        });
    }

    @Bean AutomaticCheck secretsCheck(EnvironmentSecrets secrets) {
        return new Check("SECRETS_PROVISIONED", () -> outcome(secrets.developmentDefaults() ? Status.PARTIAL : Status.IMPLEMENTED,
                "developmentKeysInUse=" + secrets.developmentDefaults()));
    }

    private static AutomaticCheck.Outcome outcome(Status status, String evidence) { return new AutomaticCheck.Outcome(status, evidence); }
}
