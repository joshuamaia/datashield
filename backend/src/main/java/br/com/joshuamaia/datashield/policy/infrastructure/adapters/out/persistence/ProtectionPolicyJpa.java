package br.com.joshuamaia.datashield.policy.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface ProtectionPolicyJpa extends JpaRepository<ProtectionPolicyEntity, UUID> {
    Page<ProtectionPolicyEntity> findByStatus(br.com.joshuamaia.datashield.policy.domain.ProtectionPolicy.Status status, Pageable page);
    List<ProtectionPolicyEntity> findByStatus(br.com.joshuamaia.datashield.policy.domain.ProtectionPolicy.Status status);
}
