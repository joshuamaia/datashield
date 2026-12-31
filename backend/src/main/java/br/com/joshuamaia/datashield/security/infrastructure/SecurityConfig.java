package br.com.joshuamaia.datashield.security.infrastructure;

import br.com.joshuamaia.datashield.shared.domain.AuditOutcome;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static br.com.joshuamaia.datashield.shared.application.Roles.*;

@Configuration
@EnableMethodSecurity
class SecurityConfig {

    private static final Set<String> KNOWN_ROLES = Set.of(ADMIN, SECURITY_ANALYST, AUDITOR, VIEWER);
    private static final String API = "/api/v1";

    /** The API is stateless and accepts bearer tokens only, so there is no ambient credential for CSRF to abuse. */
    @Bean
    SecurityFilterChain api(HttpSecurity http, AuditTrail audit, JsonMapper json) throws Exception {
        String[] analysis = {API + "/scans/**", API + "/files/**", API + "/jobs/**", API + "/detection-rules/**", API + "/protection/text"};
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h.contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'")))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health/**", "/actuator/prometheus", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(API + "/audit/sessions").authenticated()
                        .requestMatchers(API + "/audit/**").hasAnyRole(ADMIN, AUDITOR)
                        .requestMatchers(API + "/reports/**").hasAnyRole(ADMIN, AUDITOR, SECURITY_ANALYST)
                        .requestMatchers(analysis).hasAnyRole(ADMIN, SECURITY_ANALYST)
                        .requestMatchers(HttpMethod.POST, API + "/risks/assess").hasAnyRole(ADMIN, SECURITY_ANALYST)
                        .requestMatchers(HttpMethod.PUT, API + "/classifications/matrix/**").hasAnyRole(ADMIN, SECURITY_ANALYST)
                        .requestMatchers(HttpMethod.POST, API + "/policies/*/simulate").hasAnyRole(ADMIN, SECURITY_ANALYST)
                        .requestMatchers(HttpMethod.GET, API + "/policies/**").authenticated()
                        .requestMatchers(API + "/policies/**").hasAnyRole(ADMIN, SECURITY_ANALYST)
                        .requestMatchers(HttpMethod.GET, API + "/compliance/**").authenticated()
                        .requestMatchers(API + "/compliance/**").hasAnyRole(ADMIN, SECURITY_ANALYST)
                        .requestMatchers(API + "/**").hasAnyRole(ADMIN, SECURITY_ANALYST, AUDITOR, VIEWER)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(jwt -> jwt.jwtAuthenticationConverter(converter()))
                        .authenticationEntryPoint((request, response, e) -> problem(json, response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication is required")))
                .exceptionHandling(e -> e.accessDeniedHandler((request, response, denied) -> {
                    recordDenial(audit, request);
                    problem(json, response, HttpStatus.FORBIDDEN, "ACCESS_DENIED", "Your profile does not allow this operation");
                }))
                .build();
    }

    private static void recordDenial(AuditTrail audit, HttpServletRequest request) {
        CurrentUser user = JwtUsers.from(SecurityContextHolder.getContext().getAuthentication());
        if (user == null) return;
        // Only the resource family is stored: the rest of the path is user input.
        String[] segments = request.getRequestURI().split("/");
        String resource = segments.length > 3 && segments[3].matches("[a-z-]{1,30}") ? segments[3] : "unknown";
        audit.record(AuditTrail.Entry.success(user, "ACCESS_DENIED").outcome(AuditOutcome.DENIED)
                .with(Map.of("method", request.getMethod(), "resource", resource)));
    }

    private static void problem(JsonMapper json, HttpServletResponse response, HttpStatus status, String code, String detail) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(response.getOutputStream(), problem);
    }

    private static JwtAuthenticationConverter converter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> access = jwt.getClaimAsMap("realm_access");
            Object roles = access == null ? null : access.get("roles");
            if (!(roles instanceof List<?> list)) return List.of();
            return list.stream().map(String::valueOf).filter(KNOWN_ROLES::contains)
                    .<org.springframework.security.core.GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
        });
        return converter;
    }
}
