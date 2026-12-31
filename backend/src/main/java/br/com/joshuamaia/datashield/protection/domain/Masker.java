package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType;

import java.util.BitSet;
import java.util.function.IntPredicate;

/** Masking hides characters for display; by itself it is neither anonymisation nor pseudonymisation. */
public final class Masker {

    private Masker() { }

    public static String mask(String value, DataType type, MaskingConfig config) {
        if (value == null || value.isEmpty()) return value;
        int total = config.preserveFormat() ? (int) value.chars().filter(Character::isLetterOrDigit).count() : value.length();
        return switch (config.mode()) {
            case FULL -> hide(value, config, i -> true);
            case KEEP_PREFIX -> hide(value, config, i -> i >= clamp(config.visibleStart(), total));
            case KEEP_SUFFIX -> hide(value, config, i -> i < total - clamp(config.visibleEnd(), total));
            case KEEP_BOTH -> config.visibleStart() + config.visibleEnd() >= total ? hide(value, config, i -> true)
                    : hide(value, config, i -> i >= config.visibleStart() && i < total - config.visibleEnd());
            case POSITIONS -> {
                BitSet hidden = config.hiddenPositions();
                yield hide(value, config, hidden::get);
            }
            case TYPE_DEFAULT -> byType(value, type, config);
        };
    }

    public static String partial(String value, DataType type) { return mask(value, type, MaskingConfig.DEFAULT); }

    /** A value that would be left fully visible is hidden instead. */
    private static int clamp(int visible, int total) { return visible >= total ? 0 : visible; }

    private static String byType(String value, DataType type, MaskingConfig c) {
        int total = (int) value.chars().filter(Character::isLetterOrDigit).count();
        return switch (type == null ? DataType.CUSTOM : type) {
            case CPF -> formatted(value, c, i -> i < 6 || i > 8);
            case CNPJ -> formatted(value, c, i -> i < 8 || i > 11);
            case CREDIT_CARD -> formatted(value, c, i -> i < total - 4);
            case CEP -> formatted(value, c, i -> i > 2);
            case EMAIL -> email(value, c);
            case PIX_KEY -> value.indexOf('@') > 0 ? email(value, c) : formatted(value, c, i -> i < total - 3);
            case PERSON_NAME -> name(value, c);
            case IP_ADDRESS -> tail(value, c, value.indexOf(':') >= 0 ? ':' : '.');
            case URL -> url(value, c);
            // Everything else reveals nothing: a partially visible secret or diagnosis is still a leak.
            default -> formatted(value, c, i -> true);
        };
    }

    private static String formatted(String value, MaskingConfig c, IntPredicate hidden) {
        return hide(value, new MaskingConfig(MaskingConfig.Mode.FULL, 0, 0, null, c.maskCharacter(), true), hidden);
    }

    private static String email(String value, MaskingConfig c) {
        int at = value.indexOf('@');
        if (at <= 0) return formatted(value, c, i -> true);
        if (at == 1) return c.maskCharacter() + value.substring(at);
        return value.charAt(0) + repeat(c, at - 1) + value.substring(at);
    }

    private static String name(String value, MaskingConfig c) {
        StringBuilder out = new StringBuilder(value.length());
        boolean first = true;
        for (char ch : value.toCharArray()) {
            boolean word = Character.isLetterOrDigit(ch);
            out.append(word && !first ? c.maskCharacter() : ch);
            first = !word;
        }
        return out.toString();
    }

    private static String tail(String value, MaskingConfig c, char separator) {
        int first = value.indexOf(separator);
        int second = value.indexOf(separator, first + 1);
        int keep = second > 0 ? second : Math.max(first, 0);
        return value.substring(0, keep) + value.substring(keep).replaceAll("[0-9a-fA-F]", java.util.regex.Matcher.quoteReplacement(String.valueOf(c.maskCharacter())));
    }

    private static String url(String value, MaskingConfig c) {
        int host = value.indexOf("://");
        int path = value.indexOf('/', host + 3);
        return path < 0 ? value : value.substring(0, path + 1) + repeat(c, Math.min(8, value.length() - path - 1));
    }

    private static String repeat(MaskingConfig c, int times) { return String.valueOf(c.maskCharacter()).repeat(times); }

    private static String hide(String value, MaskingConfig c, IntPredicate hidden) {
        StringBuilder out = new StringBuilder(value.length());
        int index = 0;
        for (char ch : value.toCharArray()) {
            if (c.preserveFormat() && !Character.isLetterOrDigit(ch)) out.append(ch);
            else out.append(hidden.test(index++) ? c.maskCharacter() : ch);
        }
        return out.toString();
    }
}
