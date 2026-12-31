package br.com.joshuamaia.datashield.cryptography.application.ports.out;

/** Slow, salted password hashing. */
public interface PasswordHasher {
    enum Scheme { ARGON2ID, BCRYPT }
    String hash(Scheme scheme, String password);
    boolean verify(String password, String hash);
}
