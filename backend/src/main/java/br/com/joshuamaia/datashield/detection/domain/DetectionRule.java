package br.com.joshuamaia.datashield.detection.domain;

import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;

import java.time.Instant;
import java.util.UUID;

/** Detection rule written by a user. {@code fieldHint} optionally restricts it to matching field names. */
public record DetectionRule(UUID id, String ownerId, String name, String description, String pattern, String fieldHint,
                            int confidence, ClassificationLevel classification, boolean enabled,
                            Instant createdAt, Instant updatedAt, long version) {
    public static final int MAX_PATTERN_LENGTH = 200;
}
