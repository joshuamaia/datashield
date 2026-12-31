package br.com.joshuamaia.datashield.shared.application;

import java.util.Set;

/** Authenticated principal. {@code id} is the immutable subject issued by the identity provider. */
public record CurrentUser(String id, String username, Set<String> roles) {
    public boolean hasAny(String... expected) {
        for (String role : expected) if (roles.contains(role)) return true;
        return false;
    }
}
