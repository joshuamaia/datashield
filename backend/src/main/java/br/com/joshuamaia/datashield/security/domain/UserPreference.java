package br.com.joshuamaia.datashield.security.domain;

public record UserPreference(String userId, Theme theme, Language language) {
    public enum Theme { SYSTEM, LIGHT, DARK }
    public enum Language { PT_BR, EN_US }

}
