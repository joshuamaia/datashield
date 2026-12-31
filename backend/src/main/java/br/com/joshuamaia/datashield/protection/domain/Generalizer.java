package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reduces precision. {@code level} goes from 1 (light) to 3 (coarse). */
public final class Generalizer {

    private static final Pattern YEAR = Pattern.compile("(?:^|\\D)((?:19|20)\\d{2})(?:\\D|$)");
    private static final int[] AGE_BANDS = {5, 10, 20};

    private Generalizer() { }

    public static String generalize(String value, DataType type, int level) {
        int step = Math.clamp(level, 1, 3);
        return switch (type) {
            case AGE -> age(value, AGE_BANDS[step - 1]);
            case CEP -> cep(value, new int[]{5, 3, 1}[step - 1]);
            case BIRTH_DATE -> birth(value, step);
            case IP_ADDRESS -> ip(value);
            case FINANCIAL_DATA -> amount(value, step);
            case PERSON_NAME -> initials(value);
            case ADDRESS -> value.replaceAll("[\\d].*$", "").replaceAll("[,\\s]+$", "") + ", [...]";
            case EMAIL -> value.indexOf('@') > 0 ? "[...]" + value.substring(value.indexOf('@')) : "[...]";
            case PHONE -> phone(value);
            case URL -> value.replaceAll("^(\\w+://[^/]+).*$", "$1");
            default -> "[" + type.category().name() + "]";
        };
    }

    /** Bands are half-open: {@code 35-40} means 35 up to, but not including, 40. */
    static String age(String value, int band) {
        try {
            int start = Integer.parseInt(value.strip()) / band * band;
            return start + "-" + (start + band);
        } catch (NumberFormatException e) {
            return "[AGE]";
        }
    }

    private static String cep(String value, int visible) {
        StringBuilder out = new StringBuilder();
        int seen = 0;
        for (char c : value.toCharArray()) out.append(!Character.isDigit(c) || seen++ < visible ? c : '*');
        return out.toString();
    }

    private static String birth(String value, int step) {
        Matcher m = YEAR.matcher(value);
        if (!m.find()) return "[DATE]";
        int year = Integer.parseInt(m.group(1));
        int band = new int[]{1, 5, 10}[step - 1];
        int start = year / band * band;
        return band == 1 ? String.valueOf(year) : start + "-" + (start + band);
    }

    private static String ip(String value) {
        return value.indexOf(':') >= 0 ? value.split(":")[0] + "::/16" : value.substring(0, value.lastIndexOf('.')) + ".0/24";
    }

    private static String amount(String value, int step) {
        String digits = value.replaceAll("[^\\d.,-]", "");
        if (digits.matches(".*,\\d{1,2}$")) digits = digits.replace(".", "").replace(',', '.');
        else digits = digits.replace(",", "");
        try {
            long band = new long[]{1_000, 5_000, 25_000}[step - 1];
            long start = Math.floorDiv(new BigDecimal(digits).longValue(), band) * band;
            return start + "-" + (start + band);
        } catch (NumberFormatException e) {
            return "[AMOUNT]";
        }
    }

    private static String initials(String value) {
        StringBuilder out = new StringBuilder();
        for (String word : value.strip().split("\\s+")) if (!word.isEmpty()) out.append(Character.toUpperCase(word.charAt(0))).append('.');
        return out.toString();
    }

    private static String phone(String value) {
        String digits = value.replaceAll("\\D", "");
        if (digits.length() > 11 && digits.startsWith("55")) digits = digits.substring(2);
        return digits.length() < 10 ? "[PHONE]" : "(" + digits.substring(0, 2) + ") [...]";
    }
}
