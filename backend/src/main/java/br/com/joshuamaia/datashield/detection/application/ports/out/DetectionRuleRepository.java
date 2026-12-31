package br.com.joshuamaia.datashield.detection.application.ports.out;

import br.com.joshuamaia.datashield.detection.domain.DetectionRule;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DetectionRuleRepository {
    List<DetectionRule> findByOwner(String ownerId);
    Optional<DetectionRule> findByIdAndOwner(UUID id, String ownerId);
    DetectionRule save(DetectionRule rule);
    void delete(UUID id);
}
