package br.com.joshuamaia.datashield.protection.application.ports.in;

import br.com.joshuamaia.datashield.protection.domain.*;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

public interface ProtectValues {

    record Item(String value, DataType type) { }
    record Column(DataType type, ProtectionTechnique technique, int level) { }
    record Dataset(List<Map<String, String>> rows, KAnonymity.Report before, KAnonymity.Report after) { }

    /** New isolated context. Values keep the same pseudonym within {@code scope}. */
    ProtectionContext newContext(String ownerId, String scope, UnaryOperator<String> encryptor);

    String protect(ProtectionTechnique technique, String value, DataType type, ProtectionStrategy.Options options, ProtectionContext context);

    List<String> mask(CurrentUser user, List<Item> items, MaskingConfig config);

    List<String> transform(CurrentUser user, String operation, List<Item> items, ProtectionTechnique technique, int level, String scope);

    Dataset anonymizeDataset(CurrentUser user, List<Map<String, String>> rows, Map<String, Column> columns, List<String> quasiIdentifiers, int targetK);
}
