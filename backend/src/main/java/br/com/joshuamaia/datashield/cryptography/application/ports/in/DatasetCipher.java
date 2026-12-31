package br.com.joshuamaia.datashield.cryptography.application.ports.in;

import java.util.UUID;
import java.util.function.UnaryOperator;

/** Encrypts the fields of a data set with a temporary key that its owner can use in the Cryptography Studio. */
public interface DatasetCipher {
    record Session(UUID keyId, UnaryOperator<String> encryptor) { }
    Session open(String ownerId);
}
