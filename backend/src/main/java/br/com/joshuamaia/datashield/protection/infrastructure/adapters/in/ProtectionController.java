package br.com.joshuamaia.datashield.protection.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.protection.application.ports.in.ProtectValues;
import br.com.joshuamaia.datashield.protection.application.ports.in.ProtectValues.*;
import br.com.joshuamaia.datashield.protection.domain.KAnonymity;
import br.com.joshuamaia.datashield.protection.domain.MaskingConfig;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique.*;

@RestController
@RequestMapping("/api/v1/protection")
class ProtectionController {

    private static final Set<ProtectionTechnique> ANONYMIZATION = Set.of(SUPPRESS, GENERALIZE, SYNTHETIC);
    private static final Set<ProtectionTechnique> PSEUDONYMIZATION = Set.of(PSEUDONYMIZE_HMAC, TOKENIZE);
    private static final int MAX_CELL = 500;

    record ItemRequest(@NotNull @Size(max = 2_000) String value, @NotNull DataType type) { }
    record ConfigRequest(MaskingConfig.Mode mode, @Min(0) @Max(100) int visibleStart, @Min(0) @Max(100) int visibleEnd, @Size(max = 200) String positions,
                         @Size(min = 1, max = 1) String maskCharacter, Boolean preserveFormat) {
        MaskingConfig toDomain() {
            return new MaskingConfig(mode, visibleStart, visibleEnd, positions, maskCharacter == null ? '*' : maskCharacter.charAt(0), preserveFormat == null || preserveFormat);
        }
    }
    record MaskingRequest(@NotEmpty @Size(max = 200) List<@Valid ItemRequest> items, @Valid ConfigRequest config) { }
    record TransformRequest(@NotEmpty @Size(max = 200) List<@Valid ItemRequest> items, @NotNull ProtectionTechnique technique, @Min(0) @Max(3) int level,
                            @Size(max = 60) String scope) { }
    record ColumnRequest(@NotNull DataType type, @NotNull ProtectionTechnique technique, @Min(0) @Max(3) int level) { }
    record DatasetRequest(@NotEmpty @Size(max = 1_000) List<@NotNull @Size(max = 30) Map<String, @Size(max = MAX_CELL) String>> rows,
                          @NotNull @Size(max = 30) Map<String, @Valid ColumnRequest> columns, @NotEmpty @Size(max = 10) List<@NotBlank String> quasiIdentifiers,
                          @Min(2) @Max(100) int targetK) { }
    record ValuesResponse(List<String> results, LocalizedText notice) { }
    record DatasetResponse(List<Map<String, String>> rows, KAnonymity.Report before, KAnonymity.Report after, LocalizedText notice) { }

    private static final LocalizedText MASKING_NOTICE = LocalizedText.of(
            "Mascarar oculta o valor na exibição; não equivale necessariamente a anonimizar.", "Masking hides the value on display; it is not necessarily anonymisation.");
    private static final LocalizedText ANONYMIZATION_NOTICE = LocalizedText.of(
            "A técnica reduz o risco de reidentificação, mas isoladamente não garante anonimização irreversível nem conformidade legal.",
            "The technique lowers the re-identification risk but alone guarantees neither irreversible anonymisation nor legal compliance.");
    private static final LocalizedText PSEUDONYMIZATION_NOTICE = LocalizedText.of(
            "Dados pseudonimizados continuam sendo dados pessoais: quem tem a chave ou a tabela pode religá-los ao titular.",
            "Pseudonymised data is still personal data: whoever holds the key or the table can link it back to the person.");

    private final ProtectValues protection;

    ProtectionController(ProtectValues protection) { this.protection = protection; }

    @PostMapping("/masking")
    ValuesResponse mask(CurrentUser user, @Valid @RequestBody MaskingRequest request) {
        return new ValuesResponse(protection.mask(user, items(request.items()), request.config() == null ? MaskingConfig.DEFAULT : request.config().toDomain()), MASKING_NOTICE);
    }

    @PostMapping("/anonymization")
    ValuesResponse anonymize(CurrentUser user, @Valid @RequestBody TransformRequest request) {
        return transform(user, request, ANONYMIZATION, "DATA_ANONYMIZED", ANONYMIZATION_NOTICE);
    }

    @PostMapping("/pseudonymization")
    ValuesResponse pseudonymize(CurrentUser user, @Valid @RequestBody TransformRequest request) {
        return transform(user, request, PSEUDONYMIZATION, "DATA_PSEUDONYMIZED", PSEUDONYMIZATION_NOTICE);
    }

    @PostMapping("/dataset")
    DatasetResponse dataset(CurrentUser user, @Valid @RequestBody DatasetRequest request) {
        Map<String, Column> columns = new java.util.LinkedHashMap<>();
        request.columns().forEach((name, c) -> columns.put(name, new Column(c.type(), c.technique(), c.level())));
        Dataset d = protection.anonymizeDataset(user, request.rows(), columns, request.quasiIdentifiers(), request.targetK());
        return new DatasetResponse(d.rows(), d.before(), d.after(), ANONYMIZATION_NOTICE);
    }

    private ValuesResponse transform(CurrentUser user, TransformRequest r, Set<ProtectionTechnique> allowed, String operation, LocalizedText notice) {
        if (!allowed.contains(r.technique())) throw DataShieldException.invalid("TECHNIQUE_NOT_AVAILABLE", "This technique does not belong to the operation");
        String scope = r.scope() == null || r.scope().isBlank() ? "default" : r.scope().strip();
        return new ValuesResponse(protection.transform(user, operation, items(r.items()), r.technique(), r.level(), scope), notice);
    }

    private static List<Item> items(List<ItemRequest> items) { return items.stream().map(i -> new Item(i.value(), i.type())).toList(); }
}
