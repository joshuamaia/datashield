package br.com.joshuamaia.datashield.detection.domain;

import java.util.regex.Pattern;

/** Pure validation algorithms published by the issuing authorities. */
public final class Validators {

    private static final Pattern CNPJ_SHAPE = Pattern.compile("[0-9A-Z]{12}[0-9]{2}");
    private static final int[] CNPJ_WEIGHTS = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private Validators() { }

    public static boolean cpf(String value) {
        String d = value.replaceAll("\\D", "");
        if (d.length() != 11 || d.chars().distinct().count() == 1) return false;
        return cpfDigit(d, 9) == d.charAt(9) - '0' && cpfDigit(d, 10) == d.charAt(10) - '0';
    }

    /** Check digit computed over the first {@code length} digits. */
    public static int cpfDigit(CharSequence digits, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) sum += (digits.charAt(i) - '0') * (length + 1 - i);
        int rest = sum % 11;
        return rest < 2 ? 0 : 11 - rest;
    }

    /** Numeric and alphanumeric CNPJ (IN RFB 2.229/2024): each character is worth its ASCII code minus 48. */
    public static boolean cnpj(String value) {
        String c = value.replaceAll("[./\\-\\s]", "").toUpperCase(java.util.Locale.ROOT);
        if (!CNPJ_SHAPE.matcher(c).matches() || c.chars().distinct().count() == 1) return false;
        return cnpjDigit(c, 12) == c.charAt(12) - '0' && cnpjDigit(c, 13) == c.charAt(13) - '0';
    }

    private static int cnpjDigit(String c, int length) {
        int sum = 0;
        int offset = CNPJ_WEIGHTS.length - length;
        for (int i = 0; i < length; i++) sum += (c.charAt(i) - '0') * CNPJ_WEIGHTS[i + offset];
        int rest = sum % 11;
        return rest < 2 ? 0 : 11 - rest;
    }

    public static boolean luhn(String value) {
        String d = value.replaceAll("\\D", "");
        if (d.length() < 13 || d.length() > 19 || d.chars().distinct().count() == 1) return false;
        int sum = 0;
        for (int i = 0; i < d.length(); i++) {
            int n = d.charAt(d.length() - 1 - i) - '0';
            if (i % 2 == 1 && (n *= 2) > 9) n -= 9;
            sum += n;
        }
        return sum % 10 == 0;
    }

    /** Shannon entropy in bits per character. */
    public static double entropy(String value) {
        return value.chars().boxed()
                .collect(java.util.stream.Collectors.groupingBy(c -> c, java.util.stream.Collectors.counting()))
                .values().stream().mapToDouble(n -> (double) n / value.length())
                .map(p -> -p * Math.log(p) / Math.log(2)).sum();
    }
}
