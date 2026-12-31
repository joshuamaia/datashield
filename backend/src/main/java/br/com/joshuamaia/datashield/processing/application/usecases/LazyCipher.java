package br.com.joshuamaia.datashield.processing.application.usecases;

import br.com.joshuamaia.datashield.cryptography.application.ports.in.DatasetCipher;

import java.util.UUID;
import java.util.function.UnaryOperator;

/** Issues the temporary key only when a policy really asks for encryption. */
final class LazyCipher implements UnaryOperator<String> {

    private final DatasetCipher ciphers;
    private final String ownerId;
    private DatasetCipher.Session session;

    LazyCipher(DatasetCipher ciphers, String ownerId) {
        this.ciphers = ciphers;
        this.ownerId = ownerId;
    }

    @Override
    public String apply(String value) {
        if (session == null) session = ciphers.open(ownerId);
        return session.encryptor().apply(value);
    }

    UUID keyId() { return session == null ? null : session.keyId(); }
}
