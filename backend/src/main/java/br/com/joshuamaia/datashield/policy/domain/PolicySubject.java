package br.com.joshuamaia.datashield.policy.domain;

import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataType;

/** What a policy is evaluated against. */
public record PolicySubject(DataType dataType, ClassificationLevel classification, String fieldName, Purpose purpose, int confidence) {
    public enum Purpose { INTERNAL_OPERATION, ANALYTICS, SUPPORT, TESTING, MARKETING, PARTNER_SHARING }
}
