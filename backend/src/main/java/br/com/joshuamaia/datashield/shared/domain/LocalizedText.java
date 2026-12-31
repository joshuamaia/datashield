package br.com.joshuamaia.datashield.shared.domain;

/** Text produced by the domain in both supported languages. */
public record LocalizedText(String pt, String en) {
    public static LocalizedText of(String pt, String en) { return new LocalizedText(pt, en); }
}
