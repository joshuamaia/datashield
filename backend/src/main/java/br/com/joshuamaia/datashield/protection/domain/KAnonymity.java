package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataShieldException;

import java.util.*;
import java.util.stream.Collectors;

/** Educational k-anonymity measurement over the selected quasi-identifiers. */
public final class KAnonymity {

    /**
     * @param k               size of the smallest equivalence class
     * @param uniqueRecords   records whose combination of attributes is unique
     * @param recordsAtRisk   records in classes smaller than the target
     * @param maxRisk         1/k, the prosecutor risk of the most exposed record
     * @param averageRisk     classes / records
     */
    public record Report(int k, int targetK, boolean satisfied, int records, int classes, int uniqueRecords, int recordsAtRisk,
                         double maxRisk, double averageRisk, SortedMap<Integer, Integer> classSizes) { }

    private KAnonymity() { }

    public static Report assess(List<Map<String, String>> rows, List<String> quasiIdentifiers, int targetK) {
        if (rows.isEmpty() || quasiIdentifiers.isEmpty()) {
            throw DataShieldException.invalid("INVALID_DATASET", "Rows and quasi-identifiers are required");
        }
        for (String column : quasiIdentifiers) {
            if (rows.stream().noneMatch(row -> row.containsKey(column))) {
                throw DataShieldException.invalid("UNKNOWN_COLUMN", "Unknown quasi-identifier");
            }
        }
        Collection<Long> sizes = rows.stream()
                .collect(Collectors.groupingBy(row -> quasiIdentifiers.stream().map(c -> row.getOrDefault(c, "")).toList(), Collectors.counting()))
                .values();
        int k = sizes.stream().mapToInt(Long::intValue).min().orElseThrow();
        SortedMap<Integer, Integer> histogram = new TreeMap<>();
        sizes.forEach(size -> histogram.merge(size.intValue(), 1, Integer::sum));
        int atRisk = sizes.stream().mapToInt(Long::intValue).filter(size -> size < targetK).sum();
        return new Report(k, targetK, k >= targetK, rows.size(), sizes.size(), histogram.getOrDefault(1, 0), atRisk,
                1.0 / k, (double) sizes.size() / rows.size(), histogram);
    }
}
