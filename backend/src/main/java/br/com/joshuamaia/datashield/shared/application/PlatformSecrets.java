package br.com.joshuamaia.datashield.shared.application;

/** Keys supplied by the environment. Implementations must never log or expose them. */
public interface PlatformSecrets {
    byte[] pseudonymizationKey();
    byte[] auditKey();
}
