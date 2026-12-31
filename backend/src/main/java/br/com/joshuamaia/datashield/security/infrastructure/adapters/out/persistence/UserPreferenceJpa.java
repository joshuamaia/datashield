package br.com.joshuamaia.datashield.security.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface UserPreferenceJpa extends JpaRepository<UserPreferenceEntity, String> {
}
