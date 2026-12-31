package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType;

import java.security.SecureRandom;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * State shared by the strategies while one data set is transformed. Keeping it per data set is what makes tokens,
 * synthetic values and pseudonyms consistent. Instances are confined to a single thread and never persisted.
 */
public final class ProtectionContext {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final Pseudonymizer pseudonymizer;
    private final UnaryOperator<String> encryptor;
    private final Map<String, String> tokens = new HashMap<>();
    private final Map<DataType, Map<String, Integer>> sequences = new EnumMap<>(DataType.class);

    public ProtectionContext(Pseudonymizer pseudonymizer, UnaryOperator<String> encryptor) {
        this.pseudonymizer = pseudonymizer;
        this.encryptor = encryptor;
    }

    String pseudonym(String value) { return pseudonymizer.pseudonym(value); }

    String encrypt(String value) { return encryptor.apply(value); }

    String token(String value) {
        return tokens.computeIfAbsent(value, v -> {
            byte[] bytes = new byte[9];
            RANDOM.nextBytes(bytes);
            return "TOK-" + HexFormat.of().formatHex(bytes);
        });
    }

    int sequence(DataType type, String value) {
        Map<String, Integer> known = sequences.computeIfAbsent(type, t -> new HashMap<>());
        return known.computeIfAbsent(value, v -> known.size() + 1);
    }
}
