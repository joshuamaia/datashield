package br.com.joshuamaia.datashield.policy.domain;

/** Specification pattern: composable business predicate. */
@FunctionalInterface
public interface Specification<T> {
    boolean isSatisfiedBy(T candidate);

    default Specification<T> and(Specification<T> other) { return c -> isSatisfiedBy(c) && other.isSatisfiedBy(c); }
    default Specification<T> or(Specification<T> other) { return c -> isSatisfiedBy(c) || other.isSatisfiedBy(c); }
}
