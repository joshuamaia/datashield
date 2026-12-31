package br.com.joshuamaia.datashield.policy.domain;

import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

import java.util.List;

/** Versioned content of a policy: IF conditions THEN action. */
public record PolicyDefinition(Logic logic, List<Condition> conditions, Action action) {

    public enum Logic { ALL, ANY }

    /** @param generalizationLevel 1 to 3, used by GENERALIZE only */
    public record Action(ProtectionTechnique technique, int generalizationLevel) {
        public Action {
            if (technique == null) throw DataShieldException.invalid("INVALID_ACTION", "A technique is required");
            generalizationLevel = Math.clamp(generalizationLevel, 1, 3);
        }
    }

    public PolicyDefinition {
        if (logic == null) logic = Logic.ALL;
        if (conditions == null || conditions.isEmpty() || conditions.size() > 10) {
            throw DataShieldException.invalid("INVALID_CONDITION", "A policy needs 1 to 10 conditions");
        }
        if (action == null) throw DataShieldException.invalid("INVALID_ACTION", "An action is required");
        conditions = List.copyOf(conditions);
    }

    public boolean matches(PolicySubject subject) {
        Specification<PolicySubject> specification = conditions.getFirst();
        for (Condition next : conditions.subList(1, conditions.size())) {
            specification = logic == Logic.ALL ? specification.and(next) : specification.or(next);
        }
        return specification.isSatisfiedBy(subject);
    }
}
