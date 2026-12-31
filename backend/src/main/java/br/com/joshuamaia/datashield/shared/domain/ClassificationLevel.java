package br.com.joshuamaia.datashield.shared.domain;

/** Ordered from the least to the most sensitive level. */
public enum ClassificationLevel {
    PUBLIC, INTERNAL, CONFIDENTIAL, RESTRICTED;

    public ClassificationLevel max(ClassificationLevel other) {
        return other != null && other.compareTo(this) > 0 ? other : this;
    }
}
