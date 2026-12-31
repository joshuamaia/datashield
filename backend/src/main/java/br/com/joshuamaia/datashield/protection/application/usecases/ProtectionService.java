package br.com.joshuamaia.datashield.protection.application.usecases;

import br.com.joshuamaia.datashield.protection.application.ports.in.ProtectValues;
import br.com.joshuamaia.datashield.protection.domain.*;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.application.PlatformSecrets;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.UnaryOperator;

@Service
public class ProtectionService implements ProtectValues {

    private static final UnaryOperator<String> NO_CIPHER = value -> {
        throw DataShieldException.invalid("TECHNIQUE_NOT_AVAILABLE", "Encryption is available in the Cryptography Studio and in file processing");
    };

    private final ProtectionStrategies strategies = ProtectionStrategies.standard();
    private final PlatformSecrets secrets;
    private final AuditTrail audit;

    public ProtectionService(PlatformSecrets secrets, AuditTrail audit) {
        this.secrets = secrets;
        this.audit = audit;
    }

    @Override
    public ProtectionContext newContext(String ownerId, String scope, UnaryOperator<String> encryptor) {
        return new ProtectionContext(new Pseudonymizer(secrets.pseudonymizationKey(), ownerId + "|" + scope), encryptor);
    }

    @Override
    public String protect(ProtectionTechnique technique, String value, DataType type, ProtectionStrategy.Options options, ProtectionContext context) {
        return strategies.protect(technique, value, type, options, context);
    }

    @Override
    public List<String> mask(CurrentUser user, List<Item> items, MaskingConfig config) {
        List<String> result = items.stream().map(item -> Masker.mask(item.value(), item.type(), config)).toList();
        audit.record(AuditTrail.Entry.success(user, "DATA_MASKED").measured(items.size(), 0).with(Map.of("mode", config.mode().name())));
        return result;
    }

    @Override
    public List<String> transform(CurrentUser user, String operation, List<Item> items, ProtectionTechnique technique, int level, String scope) {
        ProtectionContext context = newContext(user.id(), scope, NO_CIPHER);
        var options = new ProtectionStrategy.Options(MaskingConfig.DEFAULT, level);
        List<String> result = items.stream().map(item -> strategies.protect(technique, item.value(), item.type(), options, context)).toList();
        audit.record(AuditTrail.Entry.success(user, operation).measured(items.size(), 0).with(Map.of("technique", technique.name())));
        return result;
    }

    @Override
    public Dataset anonymizeDataset(CurrentUser user, List<Map<String, String>> rows, Map<String, Column> columns, List<String> quasi, int targetK) {
        KAnonymity.Report before = KAnonymity.assess(rows, quasi, targetK);
        ProtectionContext context = newContext(user.id(), "dataset-" + UUID.randomUUID(), NO_CIPHER);
        List<Map<String, String>> transformed = new ArrayList<>(rows.size());
        for (Map<String, String> row : rows) {
            Map<String, String> copy = new LinkedHashMap<>(row);
            columns.forEach((name, c) -> copy.computeIfPresent(name, (k, v) -> strategies.protect(c.technique(), v, c.type(),
                    new ProtectionStrategy.Options(MaskingConfig.DEFAULT, c.level()), context)));
            transformed.add(copy);
        }
        KAnonymity.Report after = KAnonymity.assess(transformed, quasi, targetK);
        audit.record(AuditTrail.Entry.success(user, "DATASET_ANONYMIZED").measured(rows.size(), 0)
                .with(Map.of("kBefore", String.valueOf(before.k()), "kAfter", String.valueOf(after.k()))));
        return new Dataset(transformed, before, after);
    }
}
