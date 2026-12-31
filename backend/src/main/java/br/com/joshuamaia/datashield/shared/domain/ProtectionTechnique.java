package br.com.joshuamaia.datashield.shared.domain;

/**
 * Techniques available to policies and laboratories. {@code strength} is only used to break ties
 * between conflicting policies: the stronger technique wins.
 */
public enum ProtectionTechnique {
    NONE(0, false),
    HASH_SHA256(20, false),
    MASK_PARTIAL(30, false),
    GENERALIZE(40, false),
    PSEUDONYMIZE_HMAC(50, false),
    TOKENIZE(60, false),
    SYNTHETIC(70, false),
    ENCRYPT_AES_GCM(80, true),
    MASK_FULL(90, false),
    SUPPRESS(100, false);

    private final int strength;
    private final boolean reversible;

    ProtectionTechnique(int strength, boolean reversible) {
        this.strength = strength;
        this.reversible = reversible;
    }

    public int strength() { return strength; }
    public boolean reversible() { return reversible; }
}
