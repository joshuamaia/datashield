package br.com.joshuamaia.datashield.processing.domain;

import br.com.joshuamaia.datashield.shared.domain.DataShieldException;

import java.util.Locale;

public enum FileFormat {
    CSV("text/csv"), JSON("application/json"), XML("application/xml"),
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), TXT("text/plain");

    private final String mediaType;
    FileFormat(String mediaType) { this.mediaType = mediaType; }
    public String mediaType() { return mediaType; }
    public String extension() { return name().toLowerCase(Locale.ROOT); }

    public static FileFormat fromFileName(String name) {
        String extension = name == null ? "" : name.substring(name.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
        for (FileFormat format : values()) if (format.name().equals(extension)) return format;
        throw DataShieldException.invalid("UNSUPPORTED_FILE_TYPE", "Supported types are CSV, JSON, XML, XLSX and TXT");
    }
}
