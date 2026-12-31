package br.com.joshuamaia.datashield.processing.domain;

import br.com.joshuamaia.datashield.detection.domain.DetectionMethod;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

import java.time.Instant;
import java.util.UUID;

/** Metadata of an occurrence. The value itself is deliberately absent. */
public record Finding(UUID id, UUID analysisId, DataType type, int line, int column, String fieldName, int confidence,
                      DetectionMethod method, boolean confirmed, String ruleId, ClassificationLevel suggestedLevel,
                      ClassificationLevel level, ProtectionTechnique recommended, ProtectionTechnique applied,
                      String overrideReason, String overriddenBy, Instant overriddenAt) {

    public Finding reclassify(ClassificationLevel newLevel, String reason, String user, Instant now) {
        return new Finding(id, analysisId, type, line, column, fieldName, confidence, method, confirmed, ruleId, suggestedLevel, newLevel,
                recommended, applied, reason, user, now);
    }
}
