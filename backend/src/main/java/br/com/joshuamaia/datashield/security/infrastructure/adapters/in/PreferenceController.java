package br.com.joshuamaia.datashield.security.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.security.application.ports.out.PreferenceRepository;
import br.com.joshuamaia.datashield.security.domain.UserPreference;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Plain storage without business rules, hence no use case between the controller and the port. */
@RestController
@RequestMapping("/api/v1/preferences")
class PreferenceController {

    record Preferences(@NotNull UserPreference.Theme theme, @NotNull UserPreference.Language language) {
        static Preferences of(UserPreference p) { return new Preferences(p.theme(), p.language()); }
    }

    private final PreferenceRepository repository;

    PreferenceController(PreferenceRepository repository) { this.repository = repository; }

    /** 204 while nothing was saved: the choice made before the login keeps standing. */
    @GetMapping ResponseEntity<Preferences> get(CurrentUser user) {
        return repository.find(user.id()).map(Preferences::of).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping Preferences save(CurrentUser user, @Valid @RequestBody Preferences p) { return Preferences.of(repository.save(new UserPreference(user.id(), p.theme(), p.language()))); }
}
