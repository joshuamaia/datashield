package br.com.joshuamaia.datashield.policy.domain;

import br.com.joshuamaia.datashield.shared.domain.*;

import java.util.*;

/**
 * Deterministic evaluation. When several policies match, the winner is chosen by: higher priority, then stronger
 * technique, then older policy, then id. The outcome never depends on the order in which policies were loaded.
 */
public final class PolicyEngine {

    public static final Comparator<ProtectionPolicy> PRECEDENCE = Comparator.comparingInt(ProtectionPolicy::priority).reversed()
            .thenComparing(Comparator.<ProtectionPolicy>comparingInt(p -> p.definition().action().technique().strength()).reversed())
            .thenComparing(ProtectionPolicy::createdAt).thenComparing(ProtectionPolicy::id);

    /** @param overridden policies that also matched but lost */
    public record Decision(ProtectionPolicy winner, List<ProtectionPolicy> overridden) {
        public PolicyDefinition.Action action() { return winner.definition().action(); }
    }

    /** Two policies that can match the same data and disagree about the action. */
    public record Conflict(ProtectionPolicy winner, ProtectionPolicy loser, PolicySubject example, boolean samePriority) { }

    private final List<ProtectionPolicy> ordered;

    public PolicyEngine(Collection<ProtectionPolicy> policies) { this.ordered = policies.stream().sorted(PRECEDENCE).toList(); }

    public Optional<Decision> decide(PolicySubject subject) {
        List<ProtectionPolicy> matching = ordered.stream().filter(p -> p.definition().matches(subject)).toList();
        return matching.isEmpty() ? Optional.empty() : Optional.of(new Decision(matching.getFirst(), matching.subList(1, matching.size())));
    }

    public List<Conflict> conflicts() {
        List<Conflict> found = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            for (int j = i + 1; j < ordered.size(); j++) {
                ProtectionPolicy a = ordered.get(i);
                ProtectionPolicy b = ordered.get(j);
                if (a.definition().action().equals(b.definition().action())) continue;
                witness(a.definition(), b.definition())
                        .ifPresent(example -> found.add(new Conflict(a, b, example, a.priority() == b.priority())));
            }
        }
        return found;
    }

    /** Searches for a concrete subject accepted by both definitions; all attributes have small finite domains. */
    private static Optional<PolicySubject> witness(PolicyDefinition a, PolicyDefinition b) {
        Set<String> fields = new LinkedHashSet<>(List.of("field"));
        SortedSet<Integer> confidences = new TreeSet<>(List.of(100));
        List<String> named = new ArrayList<>();
        for (PolicyDefinition d : List.of(a, b)) {
            for (Condition c : d.conditions()) {
                if (c.attribute() == Condition.Attribute.FIELD_NAME) named.addAll(c.values());
                if (c.attribute() == Condition.Attribute.CONFIDENCE) confidences.add(Integer.parseInt(c.values().getFirst()));
            }
        }
        fields.addAll(named);
        // Two CONTAINS conditions may only be satisfied together by a combined name.
        if (named.size() > 1) fields.add(String.join("", named));
        for (DataType type : DataType.values())
            for (ClassificationLevel level : ClassificationLevel.values())
                for (PolicySubject.Purpose purpose : PolicySubject.Purpose.values())
                    for (String field : fields)
                        for (int confidence : confidences) {
                            PolicySubject subject = new PolicySubject(type, level, field, purpose, confidence);
                            if (a.matches(subject) && b.matches(subject)) return Optional.of(subject);
                        }
        return Optional.empty();
    }
}
