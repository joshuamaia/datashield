package br.com.joshuamaia.datashield.compliance.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface ComplianceControlJpa extends JpaRepository<ComplianceControlEntity, String> {
}
