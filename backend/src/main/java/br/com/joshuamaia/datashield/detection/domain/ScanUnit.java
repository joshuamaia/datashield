package br.com.joshuamaia.datashield.detection.domain;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Smallest piece of content analysed at once: a text line, a CSV cell, a JSON value, an XML node...
 *
 * @param line      1-based line (or row) in the source
 * @param column    1-based column of the first character (or cell)
 * @param fieldName header, key or element name; null for free text
 */
public record ScanUnit(int line, int column, String fieldName, String text) {

    private static final Pattern KEY_VALUE = Pattern.compile(
            "^\\s{0,40}[\"']?([\\p{L}_][\\p{L}\\d_.\\- ]{1,48}?)[\"']?\\s{0,10}[:=]\\s{0,10}(?=\\S)");
    private static final int CONTEXT_WINDOW = 40;

    /** Named portion of the unit. */
    public record Field(String name, int start, int end) { }

    public static ScanUnit line(int number, String text) { return new ScanUnit(number, 1, null, text); }

    /** Field this unit represents, inferring {@code key: value} pairs from free text. Null when there is none. */
    public Field field() {
        int start = 0;
        String name = fieldName;
        if (name == null) {
            Matcher m = KEY_VALUE.matcher(text);
            if (!m.find()) return null;
            name = m.group(1);
            start = m.end();
        }
        int end = text.length();
        while (end > start && (Character.isWhitespace(text.charAt(end - 1)) || ",;".indexOf(text.charAt(end - 1)) >= 0)) end--;
        while (start < end && Character.isWhitespace(text.charAt(start))) start++;
        if (end - start >= 2 && isQuote(text.charAt(start)) && text.charAt(end - 1) == text.charAt(start)) {
            start++;
            end--;
        }
        return start < end ? new Field(name, start, end) : null;
    }

    /** Normalised words that precede a position plus the field name, used for contextual scoring. */
    public String contextBefore(int position) {
        String before = text.substring(Math.max(0, position - CONTEXT_WINDOW), position);
        return FieldDictionary.normalize((fieldName == null ? "" : fieldName + " ") + before);
    }

    private static boolean isQuote(char c) { return c == '"' || c == '\''; }
}
