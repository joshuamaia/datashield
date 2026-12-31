package br.com.joshuamaia.datashield.classification.application.ports.in;

import br.com.joshuamaia.datashield.classification.domain.ClassificationMatrix;
import br.com.joshuamaia.datashield.classification.domain.ClassificationRule;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.LocalizedText;

import java.util.List;

public interface ManageClassification {
    ClassificationMatrix matrix();
    List<ClassificationRule> rules();
    ClassificationRule updateRule(CurrentUser user, DataType type, ClassificationLevel level, String justification);
}
