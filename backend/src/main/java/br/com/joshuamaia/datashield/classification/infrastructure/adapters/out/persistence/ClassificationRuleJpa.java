package br.com.joshuamaia.datashield.classification.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.util.*;
import java.time.Instant;

interface ClassificationRuleJpa extends JpaRepository<ClassificationRuleEntity, br.com.joshuamaia.datashield.shared.domain.DataType> {
}
