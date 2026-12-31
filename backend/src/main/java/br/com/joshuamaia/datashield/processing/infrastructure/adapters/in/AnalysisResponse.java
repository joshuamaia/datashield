package br.com.joshuamaia.datashield.processing.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.processing.domain.Analysis;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.LocalizedText;

import java.time.Instant;
import java.util.UUID;

record AnalysisResponse(UUID id, Analysis.Source source, String label, FileFormat format, long records, ClassificationLevel level,
                        LocalizedText justification, Analysis.Summary summary, String correlationId, long durationMs, Instant createdAt) { }
