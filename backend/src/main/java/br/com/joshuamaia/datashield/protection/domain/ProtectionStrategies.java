package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/** Registry that resolves a technique to its strategy. */
public final class ProtectionStrategies {

    @FunctionalInterface
    private interface Transformation {
        String apply(String value, DataType type, ProtectionStrategy.Options options, ProtectionContext context);
    }

    private record Simple(ProtectionTechnique technique, Transformation transformation) implements ProtectionStrategy {
        @Override public String protect(String value, DataType type, Options options, ProtectionContext context) {
            return transformation.apply(value, type, options, context);
        }
    }

    private final Map<ProtectionTechnique, ProtectionStrategy> strategies = new EnumMap<>(ProtectionTechnique.class);

    public ProtectionStrategies(List<ProtectionStrategy> strategies) {
        strategies.forEach(s -> this.strategies.put(s.technique(), s));
    }

    public static ProtectionStrategies standard() {
        return new ProtectionStrategies(List.of(
                new Simple(ProtectionTechnique.NONE, (v, t, o, c) -> v),
                new Simple(ProtectionTechnique.MASK_PARTIAL, (v, t, o, c) -> Masker.mask(v, t, o.masking())),
                new Simple(ProtectionTechnique.MASK_FULL, (v, t, o, c) -> Masker.mask(v, t,
                        new MaskingConfig(MaskingConfig.Mode.FULL, 0, 0, null, o.masking().maskCharacter(), o.masking().preserveFormat()))),
                new Simple(ProtectionTechnique.SUPPRESS, (v, t, o, c) -> ""),
                new Simple(ProtectionTechnique.GENERALIZE, (v, t, o, c) -> Generalizer.generalize(v, t, o.generalizationLevel())),
                new Simple(ProtectionTechnique.SYNTHETIC, (v, t, o, c) -> synthetic(t, c.sequence(t, v))),
                new Simple(ProtectionTechnique.TOKENIZE, (v, t, o, c) -> c.token(v)),
                new Simple(ProtectionTechnique.PSEUDONYMIZE_HMAC, (v, t, o, c) -> c.pseudonym(v)),
                new Simple(ProtectionTechnique.HASH_SHA256, (v, t, o, c) -> sha256(v)),
                new Simple(ProtectionTechnique.ENCRYPT_AES_GCM, (v, t, o, c) -> c.encrypt(v))));
    }

    public String protect(ProtectionTechnique technique, String value, DataType type, ProtectionStrategy.Options options, ProtectionContext context) {
        ProtectionStrategy strategy = strategies.get(technique);
        if (strategy == null) throw new IllegalStateException("No strategy registered for " + technique);
        return strategy.protect(value, type, options, context);
    }

    /** Clearly fictitious replacements that use reserved domains, address ranges and all-zero documents. */
    private static String synthetic(DataType type, int n) {
        String id = String.format("%03d", n);
        return switch (type) {
            case PERSON_NAME -> "Pessoa " + id;
            case EMAIL -> "pessoa" + id + "@example.com";
            case PHONE -> "(00) 00000-" + String.format("%04d", n % 10_000);
            case CPF -> "000.000." + String.format("%03d", n % 1_000) + "-00";
            case CNPJ -> "00.000." + String.format("%03d", n % 1_000) + "/0000-00";
            case CEP -> "00000-" + String.format("%03d", n % 1_000);
            case CREDIT_CARD -> "0000 0000 0000 " + String.format("%04d", n % 10_000);
            case IP_ADDRESS -> "192.0.2." + n % 256;
            case URL -> "https://example.com/" + id;
            case BIRTH_DATE -> "1900-01-01";
            case ADDRESS -> "Rua Exemplo, " + n;
            default -> type.name() + "-" + id;
        };
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
