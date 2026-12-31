package br.com.joshuamaia.datashield.security.infrastructure.adapters.out.persistence;

import br.com.joshuamaia.datashield.security.application.ports.out.PreferenceRepository;
import br.com.joshuamaia.datashield.security.domain.UserPreference;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
class PreferencePersistence implements PreferenceRepository {

    @Mapper
    interface PreferenceMapper {
        UserPreference toDomain(UserPreferenceEntity entity);
        @Mapping(target = "updatedAt", ignore = true)
        UserPreferenceEntity toEntity(UserPreference preference);
    }

    private final UserPreferenceJpa jpa;
    private final PreferenceMapper mapper;

    PreferencePersistence(UserPreferenceJpa jpa, PreferenceMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<UserPreference> find(String userId) { return jpa.findById(userId).map(mapper::toDomain); }

    @Override public UserPreference save(UserPreference preference) { return mapper.toDomain(jpa.save(mapper.toEntity(preference))); }
}
