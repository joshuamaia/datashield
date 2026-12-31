package br.com.joshuamaia.datashield.detection.application.ports.in;

import br.com.joshuamaia.datashield.detection.domain.DetectionEngine;

/** Entry point for other modules: the native engine plus the enabled rules of a user. */
public interface BuildDetectionEngine {
    DetectionEngine nativeEngine();
    DetectionEngine forOwner(String ownerId);
}
