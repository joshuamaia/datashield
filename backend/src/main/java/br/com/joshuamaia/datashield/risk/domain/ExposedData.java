package br.com.joshuamaia.datashield.risk.domain;

import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

/** Homogeneous group of occurrences: same type, level and protection. */
public record ExposedData(DataType type, ClassificationLevel level, int occurrences, ProtectionTechnique technique) {
    public ExposedData {
        if (occurrences < 0) throw new IllegalArgumentException("Occurrences cannot be negative");
        if (technique == null) technique = ProtectionTechnique.NONE;
    }
    ExposedData with(ProtectionTechnique other) { return new ExposedData(type, level, occurrences, other); }
}
