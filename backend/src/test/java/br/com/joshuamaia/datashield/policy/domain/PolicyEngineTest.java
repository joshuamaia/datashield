package br.com.joshuamaia.datashield.policy.domain;

import br.com.joshuamaia.datashield.policy.domain.Condition.*;
import br.com.joshuamaia.datashield.policy.domain.PolicyDefinition.*;
import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;

import static br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique.*;
import static org.assertj.core.api.Assertions.*;

class PolicyEngineTest {

    private static final PolicySubject CPF = new PolicySubject(DataType.CPF, ClassificationLevel.RESTRICTED, "cpf", Purpose.SUPPORT, 99);
    private static final PolicySubject EMAIL = new PolicySubject(DataType.EMAIL, ClassificationLevel.CONFIDENTIAL, "user_email", Purpose.ANALYTICS, 90);

    private static Condition when(Attribute a, Operator o, String... values) { return new Condition(a, o, List.of(values)); }

    private static ProtectionPolicy policy(int id, int priority, ProtectionTechnique technique, Logic logic, Condition... conditions) {
        return new ProtectionPolicy(new UUID(0, id), "o", "o", "p" + id, null, 1, priority, ProtectionPolicy.Status.ACTIVE,
                new PolicyDefinition(logic, List.of(conditions), new Action(technique, 1)), Instant.ofEpochSecond(id), Instant.EPOCH, 0);
    }

    @Test void appliesTheExamplesOfTheProduct() {
        PolicyEngine engine = new PolicyEngine(List.of(
                policy(1, 10, MASK_FULL, Logic.ALL, when(Attribute.DATA_TYPE, Operator.EQUALS, "CPF"), when(Attribute.CLASSIFICATION, Operator.EQUALS, "RESTRICTED")),
                policy(2, 10, PSEUDONYMIZE_HMAC, Logic.ALL, when(Attribute.FIELD_NAME, Operator.CONTAINS, "email"), when(Attribute.PURPOSE, Operator.EQUALS, "ANALYTICS"))));
        assertThat(engine.decide(CPF)).hasValueSatisfying(d -> assertThat(d.action().technique()).isEqualTo(MASK_FULL));
        assertThat(engine.decide(EMAIL)).hasValueSatisfying(d -> assertThat(d.action().technique()).isEqualTo(PSEUDONYMIZE_HMAC));
        assertThat(engine.decide(new PolicySubject(DataType.EMAIL, ClassificationLevel.CONFIDENTIAL, "email", Purpose.SUPPORT, 90))).isEmpty();
    }

    @Test void everyOperatorIsEvaluated() {
        assertThat(when(Attribute.DATA_TYPE, Operator.IN, "CPF", "CNPJ").isSatisfiedBy(CPF)).isTrue();
        assertThat(when(Attribute.CATEGORY, Operator.NOT_EQUALS, "SECRET").isSatisfiedBy(CPF)).isTrue();
        assertThat(when(Attribute.CLASSIFICATION, Operator.AT_LEAST, "CONFIDENTIAL").isSatisfiedBy(CPF)).isTrue();
        assertThat(when(Attribute.CONFIDENCE, Operator.AT_LEAST, "95").isSatisfiedBy(EMAIL)).isFalse();
        assertThat(when(Attribute.FIELD_NAME, Operator.EQUALS, "User Email").isSatisfiedBy(EMAIL)).isTrue();
        assertThat(policy(1, 1, SUPPRESS, Logic.ANY, when(Attribute.DATA_TYPE, Operator.EQUALS, "URL"), when(Attribute.CATEGORY, Operator.EQUALS, "IDENTIFIER")).definition().matches(CPF)).isTrue();
    }

    @Test void conflictsAreResolvedTheSameWayInAnyOrder() {
        Condition cpf = when(Attribute.DATA_TYPE, Operator.EQUALS, "CPF");
        List<ProtectionPolicy> policies = new ArrayList<>(List.of(policy(1, 5, SUPPRESS, Logic.ALL, cpf), policy(2, 9, MASK_PARTIAL, Logic.ALL, cpf),
                policy(3, 9, TOKENIZE, Logic.ALL, cpf), policy(4, 9, TOKENIZE, Logic.ALL, cpf)));
        Random random = new Random(7);
        for (int i = 0; i < 20; i++) {
            Collections.shuffle(policies, random);
            PolicyEngine.Decision decision = new PolicyEngine(policies).decide(CPF).orElseThrow();
            assertThat(decision.winner().name()).isEqualTo("p3"); // priority, then strength, then age
            assertThat(decision.overridden()).extracting(ProtectionPolicy::name).containsExactly("p4", "p2", "p1");
        }
    }

    @Test void reportsOnlyRealConflicts() {
        ProtectionPolicy cpf = policy(1, 5, SUPPRESS, Logic.ALL, when(Attribute.DATA_TYPE, Operator.EQUALS, "CPF"));
        ProtectionPolicy restricted = policy(2, 5, MASK_FULL, Logic.ALL, when(Attribute.CLASSIFICATION, Operator.EQUALS, "RESTRICTED"));
        ProtectionPolicy email = policy(3, 5, MASK_FULL, Logic.ALL, when(Attribute.DATA_TYPE, Operator.EQUALS, "EMAIL"), when(Attribute.CLASSIFICATION, Operator.EQUALS, "INTERNAL"));
        List<PolicyEngine.Conflict> conflicts = new PolicyEngine(List.of(cpf, restricted, email)).conflicts();
        assertThat(conflicts).singleElement().satisfies(c -> {
            assertThat(c.winner()).isEqualTo(cpf);
            assertThat(c.samePriority()).isTrue();
            assertThat(c.example().dataType()).isEqualTo(DataType.CPF);
        });
    }

    @Test void findsConflictsBetweenPartialFieldNames() {
        assertThat(new PolicyEngine(List.of(policy(1, 1, SUPPRESS, Logic.ALL, when(Attribute.FIELD_NAME, Operator.CONTAINS, "user")),
                policy(2, 1, TOKENIZE, Logic.ALL, when(Attribute.FIELD_NAME, Operator.CONTAINS, "mail")))).conflicts()).hasSize(1);
    }

    @Test void refusesInvalidConditions() {
        for (Runnable invalid : List.<Runnable>of(() -> when(Attribute.DATA_TYPE, Operator.EQUALS, "NOPE"), () -> when(Attribute.DATA_TYPE, Operator.CONTAINS, "CPF"),
                () -> when(Attribute.CONFIDENCE, Operator.EQUALS, "10"), () -> when(Attribute.CONFIDENCE, Operator.AT_LEAST, "101"), () -> when(Attribute.CONFIDENCE, Operator.AT_LEAST, "x"),
                () -> when(Attribute.FIELD_NAME, Operator.EQUALS, "a", "b"), () -> when(Attribute.FIELD_NAME, Operator.EQUALS), () -> when(Attribute.CATEGORY, Operator.AT_LEAST, "SECRET"))) {
            assertThatThrownBy(invalid::run).isInstanceOf(DataShieldException.class);
        }
        assertThatThrownBy(() -> new PolicyDefinition(Logic.ALL, List.of(), new Action(SUPPRESS, 1))).isInstanceOf(DataShieldException.class);
        assertThatThrownBy(() -> new Action(null, 1)).isInstanceOf(DataShieldException.class);
    }
}
