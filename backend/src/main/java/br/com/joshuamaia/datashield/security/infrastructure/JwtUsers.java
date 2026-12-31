package br.com.joshuamaia.datashield.security.infrastructure;

import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.stream.Collectors;

final class JwtUsers {

    private JwtUsers() { }

    static CurrentUser from(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) return null;
        String username = jwt.getClaimAsString("preferred_username");
        return new CurrentUser(jwt.getSubject(), username == null ? jwt.getSubject() : username,
                authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).filter(a -> a != null && a.startsWith("ROLE_"))
                        .map(a -> a.substring(5)).collect(Collectors.toUnmodifiableSet()));
    }
}
