package br.com.joshuamaia.datashield.cryptography.domain;

public enum CipherAlgorithm {
    AES_256_GCM(256), RSA_OAEP_SHA256(3072), HYBRID_RSA_AES(3072);

    private final int keyBits;
    CipherAlgorithm(int keyBits) { this.keyBits = keyBits; }
    public int keyBits() { return keyBits; }
    public boolean usesKeyPair() { return this != AES_256_GCM; }
}
