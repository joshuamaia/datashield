package br.com.joshuamaia.datashield.classification.domain;

import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.LocalizedText;

import java.time.Instant;

/** One cell of the configurable classification matrix. */
public record ClassificationRule(DataType dataType, ClassificationLevel level, LocalizedText justification,
                                 String updatedBy, Instant updatedAt, long version) { }
