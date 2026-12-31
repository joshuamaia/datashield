package br.com.joshuamaia.datashield.shared.domain;

import static br.com.joshuamaia.datashield.shared.domain.DataCategory.*;

/** Kinds of information the platform knows how to detect, classify and protect. */
public enum DataType {
    CPF(IDENTIFIER, Identifiability.DIRECT),
    CNPJ(IDENTIFIER, Identifiability.NONE),
    PERSON_NAME(IDENTIFIER, Identifiability.DIRECT),
    EMAIL(CONTACT, Identifiability.DIRECT),
    PHONE(CONTACT, Identifiability.DIRECT),
    CEP(LOCATION, Identifiability.QUASI),
    ADDRESS(LOCATION, Identifiability.DIRECT),
    BIRTH_DATE(DEMOGRAPHIC, Identifiability.QUASI),
    AGE(DEMOGRAPHIC, Identifiability.QUASI),
    DEMOGRAPHIC_ATTRIBUTE(DEMOGRAPHIC, Identifiability.QUASI),
    CREDIT_CARD(FINANCIAL, Identifiability.DIRECT),
    PIX_KEY(FINANCIAL, Identifiability.DIRECT),
    FINANCIAL_DATA(FINANCIAL, Identifiability.NONE),
    HEALTH_DATA(HEALTH, Identifiability.NONE),
    IP_ADDRESS(NETWORK, Identifiability.QUASI),
    URL(NETWORK, Identifiability.NONE),
    JWT(SECRET, Identifiability.NONE),
    ACCESS_TOKEN(SECRET, Identifiability.NONE),
    API_KEY(SECRET, Identifiability.NONE),
    CREDENTIAL(SECRET, Identifiability.NONE),
    CUSTOM(DataCategory.CUSTOM, Identifiability.NONE);

    /** How much a value contributes to singling out a natural person. */
    public enum Identifiability { DIRECT, QUASI, NONE }

    private final DataCategory category;
    private final Identifiability identifiability;

    DataType(DataCategory category, Identifiability identifiability) {
        this.category = category;
        this.identifiability = identifiability;
    }

    public DataCategory category() { return category; }
    public Identifiability identifiability() { return identifiability; }
}
