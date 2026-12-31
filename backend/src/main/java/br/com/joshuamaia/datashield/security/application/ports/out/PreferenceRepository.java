package br.com.joshuamaia.datashield.security.application.ports.out;

import br.com.joshuamaia.datashield.security.domain.UserPreference;

import java.util.Optional;

public interface PreferenceRepository {
    Optional<UserPreference> find(String userId);
    UserPreference save(UserPreference preference);
}
