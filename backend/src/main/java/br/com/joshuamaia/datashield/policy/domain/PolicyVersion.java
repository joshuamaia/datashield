package br.com.joshuamaia.datashield.policy.domain;

import java.time.Instant;
import java.util.UUID;

/** Immutable snapshot kept for history and for explaining past processing. */
public record PolicyVersion(UUID id, UUID policyId, int version, String name, int priority, PolicyDefinition definition,
                            String changedBy, Instant createdAt) { }
