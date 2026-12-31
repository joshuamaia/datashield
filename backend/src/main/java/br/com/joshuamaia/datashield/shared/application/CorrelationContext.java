package br.com.joshuamaia.datashield.shared.application;

/** Correlation ID of the request being served, or null outside a request. */
public interface CorrelationContext {
    String current();
}
