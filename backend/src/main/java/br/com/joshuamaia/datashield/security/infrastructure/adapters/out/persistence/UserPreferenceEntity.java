package br.com.joshuamaia.datashield.security.infrastructure.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import br.com.joshuamaia.datashield.security.domain.UserPreference;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity @Table(name = "user_preference") @Getter @Setter
class UserPreferenceEntity {
    @Id private String userId;
    @Enumerated(EnumType.STRING) private UserPreference.Theme theme;
    @Enumerated(EnumType.STRING) private UserPreference.Language language;
    @UpdateTimestamp private Instant updatedAt;
}
