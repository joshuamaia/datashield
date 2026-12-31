package br.com.joshuamaia.datashield.playground.domain;

import br.com.joshuamaia.datashield.risk.domain.RiskModel;
import br.com.joshuamaia.datashield.shared.domain.*;

import java.util.List;

import static br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique.*;

public record Feedback(DataType type, ClassificationLevel level, ProtectionTechnique technique, int occurrences, Rating rating) {

    public enum Rating { GOOD, ACCEPTABLE, WEAK, EXCESSIVE, UNPROTECTED }

    private static final List<ProtectionTechnique> DESTROYS_UTILITY = List.of(SUPPRESS, MASK_FULL, SYNTHETIC, TOKENIZE, ENCRYPT_AES_GCM, HASH_SHA256);
    private static final List<ProtectionTechnique> SAFE_FOR_SECRETS = List.of(SUPPRESS, MASK_FULL, ENCRYPT_AES_GCM, SYNTHETIC);

    public static Feedback of(DataType type, ClassificationLevel level, ProtectionTechnique technique, int occurrences, Scenario scenario, RiskModel model) {
        return new Feedback(type, level, technique, occurrences, rate(type, level, technique, scenario, model));
    }

    private static Rating rate(DataType type, ClassificationLevel level, ProtectionTechnique technique, Scenario scenario, RiskModel model) {
        if (technique == NONE) return level.compareTo(ClassificationLevel.CONFIDENTIAL) >= 0 ? Rating.UNPROTECTED : Rating.ACCEPTABLE;
        if (scenario.mustKeep().contains(type) && DESTROYS_UTILITY.contains(technique)) return Rating.EXCESSIVE;
        if (type.category() == DataCategory.SECRET && !SAFE_FOR_SECRETS.contains(technique)) return Rating.WEAK;
        return model.effectiveness().get(technique) < .5 ? Rating.WEAK : Rating.GOOD;
    }

    public boolean acceptable() { return rating == Rating.GOOD || rating == Rating.ACCEPTABLE; }
}
