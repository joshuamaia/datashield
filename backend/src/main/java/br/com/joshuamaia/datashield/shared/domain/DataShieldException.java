package br.com.joshuamaia.datashield.shared.domain;

/** Base of the expected failures. {@code code} is stable and translated by the clients. */
public class DataShieldException extends RuntimeException {
    public enum Kind { NOT_FOUND, INVALID, CONFLICT, FORBIDDEN, TOO_LARGE, LIMIT, GONE }

    private final Kind kind;
    private final String code;

    public DataShieldException(Kind kind, String code, String message) {
        super(message);
        this.kind = kind;
        this.code = code;
    }

    public Kind kind() { return kind; }
    public String code() { return code; }

    public static DataShieldException notFound(String resource) {
        return new DataShieldException(Kind.NOT_FOUND, "RESOURCE_NOT_FOUND", resource + " was not found");
    }
    public static DataShieldException invalid(String code, String message) {
        return new DataShieldException(Kind.INVALID, code, message);
    }
    public static DataShieldException conflict(String code, String message) {
        return new DataShieldException(Kind.CONFLICT, code, message);
    }
}
