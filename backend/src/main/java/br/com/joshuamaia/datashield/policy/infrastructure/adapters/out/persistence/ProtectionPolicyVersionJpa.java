package br.com.joshuamaia.datashield.policy.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface ProtectionPolicyVersionJpa extends JpaRepository<ProtectionPolicyVersionEntity, UUID> {
    List<ProtectionPolicyVersionEntity> findByPolicyIdOrderByVersionDesc(UUID policyId);
}
