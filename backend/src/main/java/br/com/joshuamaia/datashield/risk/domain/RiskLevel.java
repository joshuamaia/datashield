package br.com.joshuamaia.datashield.risk.domain;

public enum RiskLevel {
    LOW, MODERATE, HIGH, CRITICAL;

    public static RiskLevel of(int score) {
        if (score <= 25) return LOW;
        if (score <= 50) return MODERATE;
        return score <= 75 ? HIGH : CRITICAL;
    }
}
