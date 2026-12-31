package br.com.joshuamaia.datashield.detection.application.ports.in;

import br.com.joshuamaia.datashield.detection.domain.Detection;
import br.com.joshuamaia.datashield.detection.domain.DetectionRule;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;

import java.util.List;
import java.util.UUID;

public interface ManageDetectionRules {
    record Command(String name, String description, String pattern, String fieldHint, int confidence,
                   ClassificationLevel classification, boolean enabled) { }

    List<DetectionRule> list(CurrentUser user);
    DetectionRule create(CurrentUser user, Command command);
    DetectionRule update(CurrentUser user, UUID id, Command command);
    void delete(CurrentUser user, UUID id);
    List<Detection> test(CurrentUser user, Command command, String sample);
}
