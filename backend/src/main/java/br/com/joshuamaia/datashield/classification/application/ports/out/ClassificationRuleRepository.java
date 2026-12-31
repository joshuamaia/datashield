package br.com.joshuamaia.datashield.classification.application.ports.out;

import br.com.joshuamaia.datashield.classification.domain.ClassificationRule;

import java.util.List;

public interface ClassificationRuleRepository {
    List<ClassificationRule> findAll();
    ClassificationRule save(ClassificationRule rule);
}
