package br.com.joshuamaia.datashield.security.infrastructure;

import br.com.joshuamaia.datashield.shared.application.PlatformSecrets;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class EnvironmentSecrets implements PlatformSecrets {

    private static final String DEVELOPMENT_MARK = "dev-only-";

    private final String pseudonymization;
    private final String audit;

    EnvironmentSecrets(@Value("${datashield.secrets.pseudonymization-key}") String pseudonymization,
                       @Value("${datashield.secrets.audit-key}") String audit) {
        this.pseudonymization = require("pseudonymization-key", pseudonymization);
        this.audit = require("audit-key", audit);
        if (pseudonymization.equals(audit)) throw new IllegalStateException("Each secret needs its own value");
        if (developmentDefaults()) LoggerFactory.getLogger(getClass()).warn("Development keys are in use; never keep them outside a local environment");
    }

    @Override public byte[] pseudonymizationKey() { return pseudonymization.getBytes(StandardCharsets.UTF_8); }
    @Override public byte[] auditKey() { return audit.getBytes(StandardCharsets.UTF_8); }

    public boolean developmentDefaults() { return pseudonymization.startsWith(DEVELOPMENT_MARK) || audit.startsWith(DEVELOPMENT_MARK); }

    private static String require(String name, String value) {
        if (value == null || value.length() < 32) throw new IllegalStateException("datashield.secrets." + name + " needs at least 32 characters");
        return value;
    }
}
