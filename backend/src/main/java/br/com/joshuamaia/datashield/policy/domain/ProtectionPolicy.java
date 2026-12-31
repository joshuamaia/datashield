package br.com.joshuamaia.datashield.policy.domain;

import java.time.Instant;
import java.util.UUID;

/** @param version number of the content version; @param lockVersion optimistic lock */
public record ProtectionPolicy(UUID id, String ownerId, String ownerName, String name, String description, int version, int priority,
                               Status status, PolicyDefinition definition, Instant createdAt, Instant updatedAt, long lockVersion) {

    public enum Status { DRAFT, ACTIVE, INACTIVE }

    public ProtectionPolicy withStatus(Status next, Instant now) {
        return new ProtectionPolicy(id, ownerId, ownerName, name, description, version, priority, next, definition, createdAt, now, lockVersion);
    }

    public ProtectionPolicy revise(String newName, String newDescription, int newPriority, PolicyDefinition newDefinition, Instant now) {
        return new ProtectionPolicy(id, ownerId, ownerName, newName, newDescription, version + 1, newPriority, status, newDefinition, createdAt, now, lockVersion);
    }

    public String reference() { return name + "@v" + version; }
}
