package br.com.joshuamaia.datashield.reporting.domain;

import java.time.Instant;
import java.util.List;

/** Format-independent content of a report. */
public record ReportDocument(String title, Instant generatedAt, String disclaimer, List<Section> sections) {
    public record Section(String heading, List<String> columns, List<List<String>> rows) { }
}
